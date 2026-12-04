package com.lvs.controlyourstar;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.camera.OrbitalCameraManager;
import com.lvs.controlyourstar.compat.cinematic.CinematicCompat;
import com.lvs.controlyourstar.config.LaunchCooldownTracker;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import com.lvs.controlyourstar.item.CoordinateCardItem;
import com.lvs.controlyourstar.map.ServerLive3DScanner;
import com.lvs.controlyourstar.map.ServerMapScanner;
import com.lvs.controlyourstar.network.ModNetwork;
import com.lvs.controlyourstar.network.S2CLaunchPolicyPacket;
import com.lvs.controlyourstar.registry.ModRegistry;
import com.mojang.logging.LogUtils;
import cyou.rimuru.rimulib.mc1201.RimuMod;
import cyou.rimuru.rimulib.mc1201.api.RimulibApi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(ControlYourStar.MOD_ID)
public final class ControlYourStar {
    public static final String MOD_ID = "control_your_star";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final RimuMod RIMU_MOD = RimulibApi.connect(MOD_ID, ControlYourStar.class, "1.3.1");

    public ControlYourStar() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModRegistry.register(modBus);
        ModLoadingContext.get().registerConfig(Type.SERVER, ModConfig.SERVER_SPEC);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onClientSetup);

        MinecraftForge.EVENT_BUS.addListener(this::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(this::onServerAboutToStart);
        MinecraftForge.EVENT_BUS.addListener(this::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLogin);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLogout);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerChangeDim);
        MinecraftForge.EVENT_BUS.addListener(this::onLivingDeath);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, this::onRightClickBlock);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientInit.registerModEvents(modBus));
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            CinematicCompat.registerCommon();
            RIMU_MOD.log().info("Connected Control Your Star to Rimulib {} (API {}) on {}",
                    RimulibApi.version(), RimulibApi.apiVersion(), RimulibApi.loader());
        });
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ClientInit.registerScreens();
            CinematicCompat.registerClient();
        });
    }

    private void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ServerMapScanner.tick(event.getServer());
            OrbitalCameraManager.tick(event.getServer());
            LaunchCutsceneManager.tick(event.getServer());
        }
    }

    private void onServerAboutToStart(ServerAboutToStartEvent event) {
        LaunchCooldownTracker.clearAll();
    }

    private void onServerStopping(ServerStoppingEvent event) {
        LaunchCooldownTracker.clearAll();
    }

    private void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetwork.sendToPlayer(sp, S2CLaunchPolicyPacket.fromConfig());
        }
    }

    private void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ServerMapScanner.clearPlayer(event.getEntity().getUUID());
        ServerLive3DScanner.clearPlayer(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer sp) {
            OrbitalCameraManager.exit(sp, false);
            LaunchCutsceneManager.finish(sp, false);
        } else {
            OrbitalCameraManager.clearPlayer(event.getEntity().getUUID());
            LaunchCutsceneManager.clearPlayer(event.getEntity().getUUID());
        }
    }

    private void onPlayerChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            OrbitalCameraManager.exit(sp, true);
            LaunchCutsceneManager.finish(sp, true);
        }
    }

    private void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            OrbitalCameraManager.exit(sp, true);
            LaunchCutsceneManager.finish(sp, true);
        }
    }

    private void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        var stack = event.getEntity().getMainHandItem();
        if (!(stack.getItem() instanceof CoordinateCardItem) || !CoordinateCardItem.hasCoordinates(stack)) {
            return;
        }
        var level = event.getLevel();
        if (!level.getBlockState(event.getPos()).is(ModRegistry.ORBITAL_CONSOLE_BLOCK.get())) {
            return;
        }
        if (!level.isClientSide && level.getBlockEntity(event.getPos()) instanceof OrbitalConsoleBlockEntity console) {
            console.importFromCoordinateCard(stack, event.getEntity());
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
