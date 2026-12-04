package com.lvs.controlyourstar.menu;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Menu compatible with both standard vanilla MenuType (for Cinematic Interactions AddonMenuStation)
 * and the 2D fallback screen.
 */
public class OrbitalConsoleMenu extends AbstractContainerMenu {
    public static final int REMOTE_SLOT = 0;

    private final BlockPos consolePos;
    private final @Nullable OrbitalConsoleBlockEntity blockEntity;
    private final ContainerLevelAccess access;

    public OrbitalConsoleMenu(int containerId, Inventory playerInv) {
        this(containerId, playerInv, BlockPos.ZERO, null, new ItemStackHandler(1));
    }

    public OrbitalConsoleMenu(int containerId, Inventory playerInv, OrbitalConsoleBlockEntity blockEntity) {
        this(containerId, playerInv,
                blockEntity != null ? blockEntity.getBlockPos() : BlockPos.ZERO,
                blockEntity,
                blockEntity != null ? blockEntity.getRemoteInventory() : new ItemStackHandler(1));
    }

    public static OrbitalConsoleMenu fromNetwork(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        BlockPos pos = extraData != null ? extraData.readBlockPos() : BlockPos.ZERO;
        if (playerInv != null && playerInv.player != null && playerInv.player.level() != null
                && playerInv.player.level().getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
            return new OrbitalConsoleMenu(containerId, playerInv, console);
        }
        return new OrbitalConsoleMenu(containerId, playerInv, pos, null, new ItemStackHandler(1));
    }

    private OrbitalConsoleMenu(
            int containerId,
            Inventory playerInv,
            BlockPos consolePos,
            @Nullable OrbitalConsoleBlockEntity blockEntity,
            IItemHandler remoteHandler
    ) {
        super(ModRegistry.ORBITAL_CONSOLE_MENU.get(), containerId);
        this.consolePos = consolePos != null ? consolePos.immutable() : BlockPos.ZERO;
        this.blockEntity = blockEntity;
        this.access = blockEntity != null && blockEntity.getLevel() != null
                ? ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos())
                : ContainerLevelAccess.NULL;

        // Slot 0: Stellar Remote dock (top center of compact 176x126 drawer)
        this.addSlot(new SlotItemHandler(remoteHandler, 0, 80, 18) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return TssBridge.isStellarRemote(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player inventory (3x9)
        int invLeft = 8;
        int invTop = 44;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, invLeft + col * 18, invTop + row * 18));
            }
        }

        // Player hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, invLeft + col * 18, invTop + 58));
        }
    }

    public BlockPos getConsolePos() {
        return consolePos;
    }

    public @Nullable OrbitalConsoleBlockEntity getBlockEntity() {
        return blockEntity;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == REMOTE_SLOT) {
            if (!this.moveItemStackTo(stack, 1, 37, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (TssBridge.isStellarRemote(stack)) {
                if (!this.moveItemStackTo(stack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= 1 && index < 28) {
                if (!this.moveItemStackTo(stack, 28, 37, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= 28 && index < 37) {
                if (!this.moveItemStackTo(stack, 1, 28, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity == null) {
            return true;
        }
        return stillValid(access, player, ModRegistry.ORBITAL_CONSOLE_BLOCK.get());
    }
}
