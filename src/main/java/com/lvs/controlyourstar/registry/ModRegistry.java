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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.TicketType;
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
    private static final Identifier ORBITAL_CONSOLE_ID =
            Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "orbital_console");
    private static final Identifier COORDINATE_CARD_ID =
            Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "coordinate_card");
    private static final Identifier CREATIVE_TAB_ID =
            Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "main");

    public static Block ORBITAL_CONSOLE_BLOCK_INSTANCE;
    public static Item ORBITAL_CONSOLE_ITEM_INSTANCE;
    public static Item COORDINATE_CARD_ITEM_INSTANCE;
    public static BlockEntityType<OrbitalConsoleBlockEntity> ORBITAL_CONSOLE_BE_INSTANCE;
    public static MenuType<OrbitalConsoleMenu> ORBITAL_CONSOLE_MENU_INSTANCE;
    public static CreativeModeTab CREATIVE_TAB_INSTANCE;

    public static TicketType SAT_ANCHOR_TICKET;
    public static TicketType SAT_VIEW_TICKET;
    public static TicketType LAUNCH_ANCHOR_TICKET;
    public static TicketType LAUNCH_PRELOAD_TICKET;
    public static TicketType RECON_TICKET;
    public static TicketType LIVE3D_TICKET;

    // Supplier accessors matching existing .get() call sites across the codebase
    public static final Supplier<Block> ORBITAL_CONSOLE_BLOCK = () -> ORBITAL_CONSOLE_BLOCK_INSTANCE;
    public static final Supplier<Item> ORBITAL_CONSOLE_ITEM = () -> ORBITAL_CONSOLE_ITEM_INSTANCE;
    public static final Supplier<Item> COORDINATE_CARD_ITEM = () -> COORDINATE_CARD_ITEM_INSTANCE;
    public static final Supplier<BlockEntityType<OrbitalConsoleBlockEntity>> ORBITAL_CONSOLE_BE = () -> ORBITAL_CONSOLE_BE_INSTANCE;
    public static final Supplier<MenuType<OrbitalConsoleMenu>> ORBITAL_CONSOLE_MENU = () -> ORBITAL_CONSOLE_MENU_INSTANCE;
    public static final Supplier<CreativeModeTab> CREATIVE_TAB = () -> CREATIVE_TAB_INSTANCE;

    private static boolean registered = false;

    private ModRegistry() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        ResourceKey<Block> consoleBlockKey = ResourceKey.create(Registries.BLOCK, ORBITAL_CONSOLE_ID);
        ORBITAL_CONSOLE_BLOCK_INSTANCE = Registry.register(
                BuiltInRegistries.BLOCK,
                consoleBlockKey,
                new OrbitalConsoleBlock(BlockBehaviour.Properties.of()
                        .setId(consoleBlockKey)
                        .mapColor(MapColor.METAL)
                        .strength(4.5f, 12.0f)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.METAL)
                        .noOcclusion()
                        .lightLevel(state -> state.getValue(OrbitalConsoleBlock.ARMED) ? 9 : (state.getValue(OrbitalConsoleBlock.LINKED) ? 6 : 2)))
        );

        ResourceKey<Item> consoleItemKey = ResourceKey.create(Registries.ITEM, ORBITAL_CONSOLE_ID);
        ORBITAL_CONSOLE_ITEM_INSTANCE = Registry.register(
                BuiltInRegistries.ITEM,
                consoleItemKey,
                new BlockItem(ORBITAL_CONSOLE_BLOCK_INSTANCE, new Item.Properties().setId(consoleItemKey).useBlockDescriptionPrefix())
        );

        ResourceKey<Item> cardItemKey = ResourceKey.create(Registries.ITEM, COORDINATE_CARD_ID);
        COORDINATE_CARD_ITEM_INSTANCE = Registry.register(
                BuiltInRegistries.ITEM,
                cardItemKey,
                new CoordinateCardItem(new Item.Properties().setId(cardItemKey).stacksTo(16))
        );

        ORBITAL_CONSOLE_BE_INSTANCE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                ORBITAL_CONSOLE_ID,
                FabricBlockEntityTypeBuilder.create(OrbitalConsoleBlockEntity::new, ORBITAL_CONSOLE_BLOCK_INSTANCE).build()
        );

        ORBITAL_CONSOLE_MENU_INSTANCE = Registry.register(
                BuiltInRegistries.MENU,
                ORBITAL_CONSOLE_ID,
                new ExtendedScreenHandlerType<>(OrbitalConsoleMenu::fromNetwork, BlockPos.STREAM_CODEC)
        );

        CREATIVE_TAB_INSTANCE = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                CREATIVE_TAB_ID,
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.control_your_star"))
                        .icon(() -> new ItemStack(ORBITAL_CONSOLE_ITEM_INSTANCE))
                        .displayItems((params, output) -> {
                            output.accept(ORBITAL_CONSOLE_ITEM_INSTANCE);
                            output.accept(COORDINATE_CARD_ITEM_INSTANCE);
                        })
                        .build()
        );
        SAT_ANCHOR_TICKET = Registry.register(
                BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "sat_anchor"),
                new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION)
        );
        SAT_VIEW_TICKET = Registry.register(
                BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "sat_view"),
                new TicketType(40L, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION)
        );
        LAUNCH_ANCHOR_TICKET = Registry.register(
                BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "launch_anchor"),
                new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION)
        );
        LAUNCH_PRELOAD_TICKET = Registry.register(
                BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "launch_preload"),
                new TicketType(120L, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION)
        );
        RECON_TICKET = Registry.register(
                BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "recon"),
                new TicketType(120L, TicketType.FLAG_LOADING)
        );
        LIVE3D_TICKET = Registry.register(
                BuiltInRegistries.TICKET_TYPE,
                Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, "live3d"),
                new TicketType(80L, TicketType.FLAG_LOADING)
        );
    }
}
