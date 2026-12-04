package com.lvs.controlyourstar.block;

import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import com.lvs.controlyourstar.item.CoordinateCardItem;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CConsoleSyncPacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

public class OrbitalConsoleBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final double MAX_INTERACT_DIST_SQ = 64.0;
    public static final BooleanProperty LINKED = BooleanProperty.create("linked");
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 16.0, 2.75, 16.0),
            Block.box(1.0, 2.75, 2.0, 15.0, 11.4, 14.8),
            Block.box(0.0, 11.4, 0.0, 16.0, 14.32, 16.0),
            Block.box(0.0, 14.32, 12.0, 2.5, 16.0, 15.2),
            Block.box(13.5, 14.32, 12.0, 16.0, 16.0, 15.2)
    );

    public OrbitalConsoleBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LINKED, false)
                .setValue(ARMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LINKED, ARMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LINKED, false)
                .setValue(ARMED, false);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrbitalConsoleBlockEntity(pos, state);
    }

    @Override
    public @Nullable MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof OrbitalConsoleBlockEntity console ? console : null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof CoordinateCardItem && CoordinateCardItem.hasCoordinates(held)) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
                if (console.importFromCoordinateCard(held, player)) {
                    return InteractionResult.CONSUME;
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                ItemStack docked = console.getRemoteInventory().getStackInSlot(0);
                if (docked.isEmpty() && TssBridge.isStellarRemote(held)) {
                    console.getRemoteInventory().setStackInSlot(0, held.copyWithCount(1));
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    TssSounds.playWorld(level, pos, TssSounds.dockInsert(), SoundSource.BLOCKS, 0.85f, 1.0f);
                    ModNetwork.sendToPlayer(serverPlayer, S2CConsoleSyncPacket.create(console, serverPlayer));
                } else if (!docked.isEmpty() && held.isEmpty()) {
                    ItemStack extracted = console.getRemoteInventory().extractItem(0, 1, false);
                    player.setItemInHand(hand, extracted);
                    TssSounds.playWorld(level, pos, TssSounds.dockEject(), SoundSource.BLOCKS, 0.85f, 1.0f);
                    ModNetwork.sendToPlayer(serverPlayer, S2CConsoleSyncPacket.create(console, serverPlayer));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
            LaunchCutsceneManager.clearStaleSessionOnInteract(serverPlayer);
            if (OrbitalCameraManager.isActive(serverPlayer.getUUID())) {
                OrbitalCameraManager.exit(serverPlayer, true);
            }
            NetworkHooks.openScreen(serverPlayer, console, console.getBlockPos());
            ModNetwork.sendToPlayer(serverPlayer, S2CConsoleSyncPacket.create(console, serverPlayer));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
                ItemStack docked = console.getRemoteInventory().getStackInSlot(0);
                if (!docked.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, docked);
                }
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
