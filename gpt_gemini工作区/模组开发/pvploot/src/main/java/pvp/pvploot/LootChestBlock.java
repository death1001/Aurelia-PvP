package pvp.pvploot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;

public final class LootChestBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty OPENED = BooleanProperty.create("opened");

    private final LootTier tier;

    public LootChestBlock(LootTier tier) {
        super(BlockBehaviour.Properties.of()
            .mapColor(tier == LootTier.LEGENDARY ? MapColor.GOLD : (tier == LootTier.RARE ? MapColor.COLOR_PURPLE : MapColor.WOOD))
            .strength(-1.0F, 3600000.0F)
            .sound(tier == LootTier.COMMON ? SoundType.WOOD : SoundType.METAL)
            .lightLevel(st -> st.getValue(OPENED) ? 0 : (tier == LootTier.LEGENDARY ? 10 : (tier == LootTier.RARE ? 7 : 4)))
            .noLootTable());
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPENED, false));
    }

    public LootTier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPENED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(OPENED, false);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LootChestBlockEntity(pos, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (Boolean.TRUE.equals(PvpLootMod.INTERNAL_SYNC.get())) return;
        if (!oldState.is(state.getBlock()) && level instanceof ServerLevel sl) {
            LootChestSavedData.get(sl).registerManualChest(pos, tier);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!Boolean.TRUE.equals(PvpLootMod.INTERNAL_SYNC.get()) && !state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            LootChestSavedData.get(sl).removeChest(pos);
            PvpLootMod.NET.send(PacketDistributor.DIMENSION.with(sl::dimension), new PvpLootMod.S2CRemoveHighlightPacket(pos));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.CONSUME;
        if (!(level.getBlockEntity(pos) instanceof LootChestBlockEntity be)) return InteractionResult.CONSUME;

        LootChestSavedData data = LootChestSavedData.get(sl);
        long curMatch = data.getCurrentMatchId();

        // 本局首次开启：清空旧残余 -> 按品质 JSON 池刷新随机物资 -> 立刻标记已开启
        if (be.getOpenedMatchId() != curMatch) {
            LootPoolManager.populateContainer(tier, be, sl.random);
            be.setOpenedMatchId(curMatch);
            data.markOpened(pos, tier);

            if (!state.getValue(OPENED)) {
                sl.setBlock(pos, state.setValue(OPENED, true), 3);
            }

            // 通知同维度客户端立即移除该宝箱的透视高亮
            PvpLootMod.NET.send(PacketDistributor.DIMENSION.with(sl::dimension), new PvpLootMod.S2CRemoveHighlightPacket(pos));

            // 品质专属开箱音效与少量粒子
            sl.playSound(null, pos, tier.openSound, SoundSource.BLOCKS, 0.9f, tier == LootTier.LEGENDARY ? 1.1f : 1.0f);
            sl.sendParticles(tier.particle, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 10, 0.3, 0.15, 0.3, 0.04);
        } else {
            sl.playSound(null, pos, SoundType.WOOD.getPlaceSound(), SoundSource.BLOCKS, 0.4f, 1.2f);
        }

        sp.openMenu(be);
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPENED) || !PvpLootConfig.AMBIENT_PARTICLES.get()) return;
        if (random.nextInt(5) != 0) return;
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
        double y = pos.getY() + 1.05;
        double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        level.addParticle(tier.particle, x, y, z, 0.0, 0.02, 0.0);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(tier.tooltipKey));
        tooltip.add(Component.literal("§8仅创造模式可摆放与拆除 · 生存模式防破坏"));
    }
}
