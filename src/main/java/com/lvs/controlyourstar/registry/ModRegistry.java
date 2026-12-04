package com.lvs.controlyourstar.registry;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.block.OrbitalConsoleBlock;
import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.item.CoordinateCardItem;
import com.lvs.controlyourstar.menu.OrbitalConsoleMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ControlYourStar.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ControlYourStar.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ControlYourStar.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ControlYourStar.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ControlYourStar.MOD_ID);

    public static final RegistryObject<Block> ORBITAL_CONSOLE_BLOCK = BLOCKS.register(
            "orbital_console",
            () -> new OrbitalConsoleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.5f, 12.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(OrbitalConsoleBlock.ARMED) ? 9 : (state.getValue(OrbitalConsoleBlock.LINKED) ? 6 : 2)))
    );

    public static final RegistryObject<Item> ORBITAL_CONSOLE_ITEM = ITEMS.register(
            "orbital_console",
            () -> new BlockItem(ORBITAL_CONSOLE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> COORDINATE_CARD_ITEM = ITEMS.register(
            "coordinate_card",
            () -> new CoordinateCardItem(new Item.Properties().stacksTo(16))
    );

    public static final RegistryObject<BlockEntityType<OrbitalConsoleBlockEntity>> ORBITAL_CONSOLE_BE = BLOCK_ENTITIES.register(
            "orbital_console",
            () -> BlockEntityType.Builder.of(OrbitalConsoleBlockEntity::new, ORBITAL_CONSOLE_BLOCK.get()).build(null)
    );

    public static final RegistryObject<MenuType<OrbitalConsoleMenu>> ORBITAL_CONSOLE_MENU = MENUS.register(
            "orbital_console",
            () -> IForgeMenuType.create(OrbitalConsoleMenu::fromNetwork)
    );

    public static final RegistryObject<CreativeModeTab> CREATIVE_TAB = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.control_your_star"))
                    .icon(() -> new ItemStack(ORBITAL_CONSOLE_ITEM.get()))
                    .displayItems((params, output) -> {
                        output.accept(ORBITAL_CONSOLE_ITEM.get());
                        output.accept(COORDINATE_CARD_ITEM.get());
                    })
                    .build()
    );

    private ModRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
    }
}
