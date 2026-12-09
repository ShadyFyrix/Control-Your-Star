package com.lvs.controlyourstar.item;

import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.bridge.TssSounds;
import com.lvs.controlyourstar.data.SavedWaypoint;
import cyou.rimuru.rimulib.mc1211.api.AimApi;
import cyou.rimuru.rimulib.mc1211.api.SkillApi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CoordinateCardItem extends Item {
    private static final String TAG_DATA = "TargetCoord";

    public CoordinateCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (level.getBlockState(pos).getBlock() instanceof OrbitalConsoleBlock) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            recordPosition(context.getItemInHand(), level, pos, player, true, null);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                recordPosition(stack, level, player.blockPosition(), player, true, null);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            LivingEntity targetEntity = AimApi.creature(sp, 256.0);
            if (targetEntity != null) {
                BlockPos pos = targetEntity.blockPosition();
                String customLabel = stack.has(DataComponents.CUSTOM_NAME)
                        ? stack.getHoverName().getString()
                        : "Track: " + targetEntity.getName().getString();
                recordPosition(stack, level, pos, sp, false, customLabel);
                TssSounds.playWorld(level, sp.blockPosition(), TssSounds.scanLock(), SoundSource.PLAYERS, 0.75f, 1.1f);
                SkillApi.deny(sp, Component.translatable("message.control_your_star.card_locked_entity",
                        targetEntity.getName().getString(), pos.getX(), pos.getY(), pos.getZ()));
            } else {
                Vec3 spot = AimApi.ground(sp, 256.0, 64.0);
                BlockPos pos = BlockPos.containing(spot);
                recordPosition(stack, level, pos, sp, true, null);
                TssSounds.playWorld(level, sp.blockPosition(), TssSounds.scanLock(), SoundSource.PLAYERS, 0.75f, 0.95f);
                SkillApi.deny(sp, Component.translatable("message.control_your_star.card_saved",
                        pos.getX(), pos.getY(), pos.getZ()));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void recordPosition(
            ItemStack stack,
            Level level,
            BlockPos pos,
            Player player,
            boolean autoY,
            @Nullable String overrideLabel
    ) {
        String label;
        if (overrideLabel != null && !overrideLabel.isBlank()) {
            label = SavedWaypoint.sanitizeName(overrideLabel);
        } else if (stack.has(DataComponents.CUSTOM_NAME)) {
            label = SavedWaypoint.sanitizeName(stack.getHoverName().getString());
        } else {
            label = "Target (" + pos.getX() + ", " + pos.getZ() + ")";
        }
        SavedWaypoint wp = new SavedWaypoint(
                label,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                autoY,
                level.dimension().location().toString()
        );
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(TAG_DATA, wp.toNbt()));
        TssSounds.playWorld(level, player.blockPosition(), TssSounds.confirm(), SoundSource.PLAYERS, 0.65f, 1.05f);
        if (overrideLabel == null) {
            player.displayClientMessage(Component.translatable("message.control_your_star.card_saved", pos.getX(), pos.getY(), pos.getZ()), true);
        }
    }

    public static boolean hasCoordinates(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        return custom != null && custom.copyTag().contains(TAG_DATA);
    }

    public static @Nullable SavedWaypoint readWaypoint(ItemStack stack) {
        if (!hasCoordinates(stack)) {
            return null;
        }
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) {
            return null;
        }
        CompoundTag tag = custom.copyTag().getCompound(TAG_DATA);
        return SavedWaypoint.fromNbt(tag);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasCoordinates(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            List<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        SavedWaypoint wp = readWaypoint(stack);
        if (wp != null) {
            tooltipAdder.add(Component.translatable("item.control_your_star.coordinate_card.bound", wp.x(), wp.y(), wp.z())
                    .withStyle(ChatFormatting.AQUA));
            tooltipAdder.add(Component.translatable("item.control_your_star.coordinate_card.dim", wp.dimension())
                    .withStyle(ChatFormatting.DARK_GRAY));
            tooltipAdder.add(Component.translatable("item.control_your_star.coordinate_card.use_hint")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipAdder.add(Component.translatable("item.control_your_star.coordinate_card.empty")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
