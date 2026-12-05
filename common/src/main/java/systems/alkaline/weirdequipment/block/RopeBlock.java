package systems.alkaline.weirdequipment.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import systems.alkaline.weirdequipment.entity.RopeReelEntity;

/** A rope hanging from the block above it. Ropes can hang from other ropes. */
public class RopeBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(6.8, 0, 6.8, 9.2, 16, 9.2);
    /** Set on the top rope once a thrown coil has laid out all of its ropes, so pulling it up can give the coil back. */
    public static final BooleanProperty FROM_COIL = BooleanProperty.create("from_coil");

    public RopeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FROM_COIL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FROM_COIL);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        return level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN, SupportType.CENTER);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        breakNextTickIfUnsupported(state, level, pos);
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        breakIfUnsupported(state, level, pos);
    }

    /** Only the top rope can be pulled up. One hanging below a wall rope belongs to that wall rope. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (RopeReelEntity.isRope(level.getBlockState(pos.above()))) return InteractionResult.PASS;
        return pullUp(level, pos, player);
    }

    /**
     * Shared with WallRopeBlock. Needs an empty hand, so holding a rope still places it against this one.
     * The ropes come back once they're all broken, see {@link RopeReelEntity}.
     */
    static InteractionResult pullUp(Level level, BlockPos top, Player player) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
        if (level instanceof ServerLevel serverLevel && !RopeReelEntity.start(serverLevel, top, player)) {
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    // Shared with WallRopeBlock. Breaking a tick later makes a long rope fall away one piece at a time.
    static void breakNextTickIfUnsupported(BlockState state, Level level, BlockPos pos) {
        if (!state.canSurvive(level, pos)) {
            level.scheduleTick(pos, state.getBlock(), 1);
        }
    }

    static void breakIfUnsupported(BlockState state, ServerLevel level, BlockPos pos) {
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
