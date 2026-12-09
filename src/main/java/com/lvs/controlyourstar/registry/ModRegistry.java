package com.lvs.controlyourstar.registry;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.item.CoordinateCardItem;
import com.lvs.controlyourstar.menu.OrbitalConsoleMenu;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;

public final class ModRegistry {
    public static final class Holder<T> implements Supplier<T> {
        private T value;
        @Override
        public T get() { return value; }
        void set(T v) { this.value = v; }
    }

    public static final Holder<Block> ORBITAL_CONSOLE_BLOCK = new Holder<>();
    public static final Holder<Item> ORBITAL_CONSOLE_ITEM = new Holder<>();
    public static final Holder<Item> COORDINATE_CARD_ITEM = new Holder<>();
    public static final Holder<BlockEntityType<OrbitalConsoleBlockEntity>> ORBITAL_CONSOLE_BE = new Holder<>();
    public static final Holder<MenuType<OrbitalConsoleMenu>> ORBITAL_CONSOLE_MENU = new Holder<>();
    public static final Holder<CreativeModeTab> CREATIVE_TAB = new Holder<>();

    private ModRegistry() {}

    public static void register() {
        Block block = Registry.register(
                BuiltInRegistries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console"),
                new OrbitalConsoleBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(4.5f, 12.0f)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.METAL)
                        .noOcclusion()
                        .lightLevel(state -> state.getValue(OrbitalConsoleBlock.ARMED) ? 9 : (state.getValue(OrbitalConsoleBlock.LINKED) ? 6 : 2)))
        );
        ORBITAL_CONSOLE_BLOCK.set(block);

        Item blockItem = Registry.register(
                BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console"),
                new BlockItem(block, new Item.Properties())
        );
        ORBITAL_CONSOLE_ITEM.set(blockItem);

        Item cardItem = Registry.register(
                BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "coordinate_card"),
                new CoordinateCardItem(new Item.Properties().stacksTo(16))
        );
        COORDINATE_CARD_ITEM.set(cardItem);

        BlockEntityType<OrbitalConsoleBlockEntity> beType = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console"),
                FabricBlockEntityTypeBuilder.create(OrbitalConsoleBlockEntity::new, block).build()
        );
        ORBITAL_CONSOLE_BE.set(beType);

        MenuType<OrbitalConsoleMenu> menuType = Registry.register(
                BuiltInRegistries.MENU,
                ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console"),
                new ExtendedScreenHandlerType<>(OrbitalConsoleMenu::fromNetwork, BlockPos.STREAM_CODEC)
        );
        ORBITAL_CONSOLE_MENU.set(menuType);

        CreativeModeTab tab = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "main"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.control_your_star"))
                        .icon(() -> new ItemStack(blockItem))
                        .displayItems((params, output) -> {
                            output.accept(blockItem);
                            output.accept(cardItem);
                        })
                        .build()
        );
        CREATIVE_TAB.set(tab);
    }
}
