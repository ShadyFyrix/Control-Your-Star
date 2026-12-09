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
import cyou.rimuru.rimulib.RimuMod;
import cyou.rimuru.rimulib.api.RimulibApi;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;

public final class ControlYourStar implements ModInitializer {
    public static final String MOD_ID = "control_your_star";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final RimuMod RIMU_MOD = RimulibApi.connect(MOD_ID, ControlYourStar.class, "1.3.1");

    @Override
    public void onInitialize() {
        ModConfig.load();
        ModRegistry.register();
        ModNetwork.registerCommon();
        CinematicCompat.registerCommon();

        RIMU_MOD.log().info("Connected Control Your Star to Rimulib {} (API {}) on {}",
                RimulibApi.version(), RimulibApi.apiVersion(), RimulibApi.loader());

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerMapScanner.tick(server);
            OrbitalCameraManager.tick(server);
            LaunchCutsceneManager.tick(server);
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> LaunchCooldownTracker.clearAll());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LaunchCooldownTracker.clearAll());

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.getPlayer();
            if (sp != null) {
                ModNetwork.sendToPlayer(sp, S2CLaunchPolicyPacket.fromConfig());
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer sp = handler.getPlayer();
            if (sp != null) {
                ServerMapScanner.clearPlayer(sp.getUUID());
                ServerLive3DScanner.clearPlayer(sp.getUUID());
                OrbitalCameraManager.exit(sp, false);
                LaunchCutsceneManager.finish(sp, false);
            }
        });

        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
            OrbitalCameraManager.exit(player, true);
            LaunchCutsceneManager.finish(player, true);
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer sp) {
                OrbitalCameraManager.exit(sp, true);
                LaunchCutsceneManager.finish(sp, true);
            }
        });

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            var stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof CoordinateCardItem) || !CoordinateCardItem.hasCoordinates(stack)) {
                return InteractionResult.PASS;
            }
            var pos = hitResult.getBlockPos();
            if (!level.getBlockState(pos).is(ModRegistry.ORBITAL_CONSOLE_BLOCK.get())) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof OrbitalConsoleBlockEntity console) {
                console.importFromCoordinateCard(stack, player);
            }
            return InteractionResult.SUCCESS;
        });
    }
}
