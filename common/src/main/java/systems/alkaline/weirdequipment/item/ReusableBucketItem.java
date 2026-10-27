package systems.alkaline.weirdequipment.item;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import systems.alkaline.weirdequipment.mixin.CauldronDispatcherAccessor;

import java.util.List;

/**
 * A water or lava bucket that's good for more than one use. Subclasses decide how much is in it and
 * what the stack turns into after taking fluid out or putting it back; this class applies that
 * everywhere a vanilla bucket works: pouring and scooping, cauldrons, dispensers, furnaces and
 * crafting. Each loader's fluid API (used by other mods' machines) is hooked up in the platform modules.
 */
public abstract class ReusableBucketItem extends BucketItem {
    protected ReusableBucketItem(Fluid content, Properties properties) {
        super(content, properties);
    }

    /** How many buckets of fluid can be taken out of this stack right now. */
    public abstract int bucketsAvailable(ItemStack stack);

    /** What the stack becomes after {@code buckets} buckets are taken out. Empty once it runs out. */
    public abstract ItemStack afterUse(ItemStack stack, int buckets);

    /** How many buckets of fluid this stack has room for. Zero for buckets that can't be refilled. */
    public int bucketsMissing(ItemStack stack) {
        return 0;
    }

    /** What the stack becomes after {@code buckets} buckets are put back in. Only called when there's room. */
    public ItemStack afterFill(ItemStack stack, int buckets) {
        return stack;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (bucketsMissing(held) > 0) {
            InteractionResult scooped = tryScoop(level, player, held);
            if (scooped != null) return scooped;
        }

        // super.use() swaps the held stack for an empty bucket when it pours, so keep a copy.
        ItemStack bucket = held.copy();
        InteractionResult result = super.use(level, player, hand);
        if (result instanceof InteractionResult.Success success && success.heldItemTransformedTo() != null) {
            return success.heldItemTransformedTo(player.hasInfiniteMaterials() ? bucket : afterUse(bucket, 1));
        }
        return result;
    }

    /**
     * Picks up a source block of this bucket's fluid, like an empty vanilla bucket would. Returns null when
     * the player isn't looking at one, so the bucket pours instead.
     */
    private @Nullable InteractionResult tryScoop(Level level, Player player, ItemStack stack) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        if (!level.getFluidState(pos).isSourceOfType(getContent())) return null;
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos.relative(hit.getDirection()), hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
        }

        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BucketPickup pickup) || pickup.pickupBlock(player, level, pos, state).isEmpty()) {
            return null;
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        pickup.getPickupSound().ifPresent(sound -> player.playSound(sound, 1.0f, 1.0f));
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        ItemStack filled = player.hasInfiniteMaterials() ? stack : afterFill(stack.copy(), 1);
        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.FILLED_BUCKET.trigger(serverPlayer, filled);
        }
        return InteractionResult.SUCCESS.heldItemTransformedTo(filled);
    }

    // The leftover after crafting with this bucket or burning it in a furnace. Vanilla's leftover is fixed per
    // item, so these overloads hook into the loaders instead: Fabric's FabricItem and NeoForge's IItemExtension.

    public @Nullable ItemStackTemplate getCraftingRemainder(ItemStack stack) {
        ItemStack after = afterUse(stack.copyWithCount(1), 1);
        return after.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(after);
    }

    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        return switch (instance) {
            case ItemStack stack -> getCraftingRemainder(stack);
            case ItemStackTemplate template -> getCraftingRemainder(template.create());
            default -> null;
        };
    }

    /** Vanilla's cauldron and dispenser handling only knows vanilla buckets, so add this one. */
    public void registerVanillaInteractions() {
        CauldronInteraction.Dispatcher sameFluidCauldron;
        CauldronInteraction pour;
        SoundEvent fillSound;
        if (getContent() == Fluids.WATER) {
            BlockState full = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            sameFluidCauldron = CauldronInteractions.WATER;
            pour = (state, level, pos, player, hand, stack) ->
                    pourIntoCauldron(level, pos, player, hand, stack, full, SoundEvents.BUCKET_EMPTY);
            fillSound = SoundEvents.BUCKET_FILL;
        } else if (getContent() == Fluids.LAVA) {
            sameFluidCauldron = CauldronInteractions.LAVA;
            // Like vanilla, lava can't be poured into a cauldron that's underwater.
            pour = (state, level, pos, player, hand, stack) -> level.getFluidState(pos.above()).is(FluidTags.WATER)
                    ? InteractionResult.CONSUME
                    : pourIntoCauldron(level, pos, player, hand, stack, Blocks.LAVA_CAULDRON.defaultBlockState(), SoundEvents.BUCKET_EMPTY_LAVA);
            fillSound = SoundEvents.BUCKET_FILL_LAVA;
        } else {
            throw new IllegalStateException("Cauldrons only hold water or lava, not " + getContent());
        }
        // A cauldron of the same fluid refills the bucket if it has room and the cauldron is full.
        CauldronInteraction takeOrPour = (state, level, pos, player, hand, stack) -> bucketsMissing(stack) > 0 && isFullCauldron(state)
                ? takeFromCauldron(level, pos, player, hand, stack, fillSound)
                : pour.interact(state, level, pos, player, hand, stack);

        for (CauldronInteraction.Dispatcher cauldron : List.of(CauldronInteractions.EMPTY, CauldronInteractions.WATER,
                CauldronInteractions.LAVA, CauldronInteractions.POWDER_SNOW)) {
            ((CauldronDispatcherAccessor) (Object) cauldron).weirdEquipment$put(this, cauldron == sameFluidCauldron ? takeOrPour : pour);
        }
        DispenserBlock.registerBehavior(this, DISPENSE);
    }

    /** Lava cauldrons are always full; water cauldrons have to be at the top level, like vanilla. */
    private static boolean isFullCauldron(BlockState state) {
        return !state.hasProperty(LayeredCauldronBlock.LEVEL) || state.getValue(LayeredCauldronBlock.LEVEL) == 3;
    }

    /** Same as vanilla's CauldronInteractions.emptyBucket, except the bucket is used once instead of emptied. */
    private InteractionResult pourIntoCauldron(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack,
                                               BlockState filled, SoundEvent sound) {
        if (!level.isClientSide()) {
            player.setItemInHand(hand, player.hasInfiniteMaterials() ? stack : afterUse(stack.copy(), 1));
            player.awardStat(Stats.FILL_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(this));
            level.setBlockAndUpdate(pos, filled);
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0f, 1.0f);
            level.gameEvent(null, GameEvent.FLUID_PLACE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Same as vanilla's CauldronInteractions.fillBucket, except the bucket gains one instead of being swapped. */
    private InteractionResult takeFromCauldron(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack,
                                               SoundEvent sound) {
        if (!level.isClientSide()) {
            player.setItemInHand(hand, player.hasInfiniteMaterials() ? stack : afterFill(stack.copy(), 1));
            player.awardStat(Stats.USE_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(this));
            level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0f, 1.0f);
            level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Same as vanilla's bucket dispensing, except the bucket is used once instead of emptied. */
    private static final DefaultDispenseItemBehavior DISPENSE = new DefaultDispenseItemBehavior() {
        private final DefaultDispenseItemBehavior dropItem = new DefaultDispenseItemBehavior();

        @Override
        protected ItemStack execute(BlockSource source, ItemStack stack) {
            ReusableBucketItem bucket = (ReusableBucketItem) stack.getItem();
            BlockPos target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
            if (bucket.emptyContents(null, source.level(), target, null)) {
                bucket.checkExtraContent(null, source.level(), stack, target);
                return this.consumeWithRemainder(source, stack, bucket.afterUse(stack.copy(), 1));
            }
            return dropItem.dispense(source, stack);
        }
    };
}
