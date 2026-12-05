package systems.alkaline.weirdequipment.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import systems.alkaline.weirdequipment.block.RopeBlock;
import systems.alkaline.weirdequipment.item.RopeCoilItem;
import systems.alkaline.weirdequipment.registry.WeirdEquipmentBlocks;
import systems.alkaline.weirdequipment.registry.WeirdEquipmentEntityTypes;
import systems.alkaline.weirdequipment.registry.WeirdEquipmentItems;

import java.util.List;

/**
 * Pulls a hanging rope back up, breaking it one piece at a time from the bottom up, then gives it to the player
 * who pulled it. A rope laid out in full by a thrown coil, and still whole, comes back as that coil.
 * Lives on the server only; clients just see the ropes breaking.
 */
public class RopeReelEntity extends Entity {
    private static final int TICKS_PER_ROPE = 2;

    private BlockPos top = BlockPos.ZERO;
    /** The next rope to break. Moves up from the bottom to {@link #top}. */
    private BlockPos next = BlockPos.ZERO;
    /** How many ropes hung there when the pull started. */
    private int length = 0;
    /** Whether a thrown coil laid out this whole rope, see {@link RopeBlock#FROM_COIL}. */
    private boolean fromCoil = false;
    private int collected = 0;
    private int ticksUntilNextRope = 0;
    private @Nullable EntityReference<Player> owner = null;
    private boolean handedOver = false;

    public RopeReelEntity(EntityType<? extends RopeReelEntity> type, Level level) {
        super(type, level);
    }

    public static boolean isRope(BlockState state) {
        return state.is(WeirdEquipmentBlocks.ROPE.get()) || state.is(WeirdEquipmentBlocks.WALL_ROPE.get());
    }

    /** Starts pulling up the rope that hangs from {@code top}. Returns false if the player isn't allowed to. */
    public static boolean start(ServerLevel level, BlockPos top, Player player) {
        if (!level.mayInteract(player, top)) return false;
        BlockPos bottom = top;
        int length = 1;
        while (level.getBlockState(bottom.below()).is(WeirdEquipmentBlocks.ROPE.get())) {
            bottom = bottom.below();
            length++;
            if (!level.mayInteract(player, bottom)) return false;
        }

        // Not while it's already being pulled up, or while a thrown coil is still unrolling into it.
        AABB column = AABB.encapsulatingFullBlocks(bottom, top);
        if (!level.getEntitiesOfClass(RopeReelEntity.class, column).isEmpty()
                || !level.getEntitiesOfClass(RopeCoilEntity.class, column.inflate(1), RopeCoilEntity::isUnrolling).isEmpty()) {
            return false;
        }

        RopeReelEntity reel = new RopeReelEntity(WeirdEquipmentEntityTypes.ROPE_REEL.get(), level);
        reel.top = top;
        reel.next = bottom;
        reel.length = length;
        reel.fromCoil = level.getBlockState(top).getValueOrElse(RopeBlock.FROM_COIL, false);
        reel.owner = EntityReference.of(player);
        reel.setPos(Vec3.atCenterOf(top));
        return level.addFreshEntity(reel);
    }

    @Override
    public void tick() {
        if (!(this.level() instanceof ServerLevel level)) return;
        if (ticksUntilNextRope > 0) {
            ticksUntilNextRope--;
            return;
        }
        ticksUntilNextRope = TICKS_PER_ROPE - 1;

        // A piece broken by something else in the meantime already dropped itself, so it's just skipped.
        if (isRope(level.getBlockState(next)) && level.destroyBlock(next, false)) {
            collected++;
        }
        if (next.getY() >= top.getY()) {
            this.discard();
        } else {
            next = next.above();
        }
    }

    /** Hands over whatever was collected, also when the reel is removed early (e.g. by /kill). */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && this.level() instanceof ServerLevel level) {
            handOver(level);
        }
        super.remove(reason);
    }

    private void handOver(ServerLevel level) {
        if (handedOver || collected <= 0) return;
        handedOver = true;

        // A coil that ran out of room, or a rope that lost pieces since, comes back as loose rope.
        Item coil = fromCoil && collected == length ? coilHolding(collected) : null;
        Player player = EntityReference.getPlayer(owner, level);
        if (player != null && !player.isAlive()) player = null;

        int left = coil != null ? 1 : collected;
        Item item = coil != null ? coil : WeirdEquipmentItems.ROPE.get();
        while (left > 0) {
            ItemStack stack = new ItemStack(item);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            if (player != null) {
                player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            } else {
                Block.popResource(level, top, stack);
            }
        }
        if (player != null) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS,
                    0.2f, (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 1.4f + 2.0f);
        }
    }

    private static @Nullable Item coilHolding(int ropes) {
        for (Item item : List.of(WeirdEquipmentItems.SMALL_ROPE_COIL.get(), WeirdEquipmentItems.LARGE_ROPE_COIL.get(),
                WeirdEquipmentItems.XL_ROPE_COIL.get())) {
            if (item instanceof RopeCoilItem coil && coil.count == ropes) return item;
        }
        return null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("top", BlockPos.CODEC, top);
        output.store("next", BlockPos.CODEC, next);
        output.putInt("length", length);
        output.putBoolean("from_coil", fromCoil);
        output.putInt("collected", collected);
        output.putInt("ticks_until_next_rope", ticksUntilNextRope);
        EntityReference.store(owner, output, "owner");
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        top = input.read("top", BlockPos.CODEC).orElse(this.blockPosition());
        next = input.read("next", BlockPos.CODEC).orElse(top);
        length = input.getIntOr("length", 0);
        fromCoil = input.getBooleanOr("from_coil", false);
        collected = input.getIntOr("collected", 0);
        ticksUntilNextRope = input.getIntOr("ticks_until_next_rope", 0);
        owner = EntityReference.read(input, "owner");
    }
}
