package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ModNetwork {
    private record C2SEntry<T>(ResourceLocation id, BiConsumer<T, FriendlyByteBuf> encoder,
                               Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {}
    private record S2CEntry<T>(ResourceLocation id, BiConsumer<T, FriendlyByteBuf> encoder,
                               Function<FriendlyByteBuf, T> decoder, Consumer<T> handler) {}

    private static final Map<Class<?>, C2SEntry<?>> C2S = new HashMap<>();
    private static final Map<Class<?>, S2CEntry<?>> S2C = new HashMap<>();
    private static boolean initialized = false;

    private ModNetwork() {}

    private static ResourceLocation id(String name) {
        return new ResourceLocation(ControlYourStar.MOD_ID, name);
    }

    private static <T> void addC2S(String name, Class<T> cls, BiConsumer<T, FriendlyByteBuf> enc,
                                   Function<FriendlyByteBuf, T> dec, BiConsumer<T, ServerPlayer> handler) {
        C2S.put(cls, new C2SEntry<>(id(name), enc, dec, handler));
    }

    private static <T> void addS2C(String name, Class<T> cls, BiConsumer<T, FriendlyByteBuf> enc,
                                   Function<FriendlyByteBuf, T> dec, Consumer<T> handler) {
        S2C.put(cls, new S2CEntry<>(id(name), enc, dec, handler));
    }

    private static void initTables() {
        if (initialized) return;
        initialized = true;
        addC2S("c2s_req_sync", C2SRequestConsoleSyncPacket.class, C2SRequestConsoleSyncPacket::encode, C2SRequestConsoleSyncPacket::decode, C2SRequestConsoleSyncPacket::handle);
        addS2C("s2c_sync", S2CConsoleSyncPacket.class, S2CConsoleSyncPacket::encode, S2CConsoleSyncPacket::decode, S2CConsoleSyncPacket::handle);
        addC2S("c2s_map_tile", C2SRequestMapTilePacket.class, C2SRequestMapTilePacket::encode, C2SRequestMapTilePacket::decode, C2SRequestMapTilePacket::handle);
        addS2C("s2c_map_tile", S2CMapTilePacket.class, S2CMapTilePacket::encode, S2CMapTilePacket::decode, S2CMapTilePacket::handle);
        addC2S("c2s_update_state", C2SUpdateConsoleStatePacket.class, C2SUpdateConsoleStatePacket::encode, C2SUpdateConsoleStatePacket::decode, C2SUpdateConsoleStatePacket::handle);
        addC2S("c2s_waypoint", C2SManageWaypointPacket.class, C2SManageWaypointPacket::encode, C2SManageWaypointPacket::decode, C2SManageWaypointPacket::handle);
        addC2S("c2s_fire_strike", C2SFireStrikePacket.class, C2SFireStrikePacket::encode, C2SFireStrikePacket::decode, C2SFireStrikePacket::handle);
        addC2S("c2s_abort_strikes", C2SAbortStrikesPacket.class, C2SAbortStrikesPacket::encode, C2SAbortStrikesPacket::decode, C2SAbortStrikesPacket::handle);
        addS2C("s2c_feedback", S2CConsoleFeedbackPacket.class, S2CConsoleFeedbackPacket::encode, S2CConsoleFeedbackPacket::decode, S2CConsoleFeedbackPacket::handle);
        addC2S("c2s_sat_cam", C2SSatelliteCameraPacket.class, C2SSatelliteCameraPacket::encode, C2SSatelliteCameraPacket::decode, C2SSatelliteCameraPacket::handle);
        addS2C("s2c_sat_cam", S2CSatelliteCameraPacket.class, S2CSatelliteCameraPacket::encode, S2CSatelliteCameraPacket::decode, S2CSatelliteCameraPacket::handle);
        addC2S("c2s_launch_cutscene", C2SLaunchCutscenePacket.class, C2SLaunchCutscenePacket::encode, C2SLaunchCutscenePacket::decode, C2SLaunchCutscenePacket::handle);
        addS2C("s2c_launch_cutscene", S2CLaunchCutscenePacket.class, S2CLaunchCutscenePacket::encode, S2CLaunchCutscenePacket::decode, S2CLaunchCutscenePacket::handle);
        addC2S("c2s_live3d", C2SRequestLive3DPacket.class, C2SRequestLive3DPacket::encode, C2SRequestLive3DPacket::decode, C2SRequestLive3DPacket::handle);
        addS2C("s2c_live3d", S2CLive3DPacket.class, S2CLive3DPacket::encode, S2CLive3DPacket::decode, S2CLive3DPacket::handle);
        addC2S("c2s_open_console", C2SOpenConsolePacket.class, C2SOpenConsolePacket::encode, C2SOpenConsolePacket::decode, C2SOpenConsolePacket::handle);
        addC2S("c2s_clear_cd", C2SClearCooldownsPacket.class, C2SClearCooldownsPacket::encode, C2SClearCooldownsPacket::decode, C2SClearCooldownsPacket::handle);
        addS2C("s2c_launch_policy", S2CLaunchPolicyPacket.class, S2CLaunchPolicyPacket::encode, S2CLaunchPolicyPacket::decode, S2CLaunchPolicyPacket::handle);
        addC2S("c2s_update_policy", C2SUpdateLaunchPolicyPacket.class, C2SUpdateLaunchPolicyPacket::encode, C2SUpdateLaunchPolicyPacket::decode, C2SUpdateLaunchPolicyPacket::handle);
    }

    @SuppressWarnings("unchecked")
    public static void registerCommon() {
        initTables();
        for (C2SEntry<?> raw : C2S.values()) {
            C2SEntry<Object> e = (C2SEntry<Object>) raw;
            ServerPlayNetworking.registerGlobalReceiver(e.id(), (server, player, handler, buf, responseSender) -> {
                Object msg = e.decoder().apply(buf);
                server.execute(() -> e.handler().accept(msg, player));
            });
        }
        S2CWardAlertPacket.registerServer();
    }

    @SuppressWarnings("unchecked")
    public static void registerClient() {
        initTables();
        for (S2CEntry<?> raw : S2C.values()) {
            S2CEntry<Object> e = (S2CEntry<Object>) raw;
            ClientPlayNetworking.registerGlobalReceiver(e.id(), (client, handler, buf, responseSender) -> {
                Object msg = e.decoder().apply(buf);
                client.execute(() -> e.handler().accept(msg));
            });
        }
    }

    @SuppressWarnings("unchecked")
    public static void sendToServer(Object packet) {
        initTables();
        C2SEntry<Object> e = (C2SEntry<Object>) C2S.get(packet.getClass());
        if (e == null) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        e.encoder().accept(packet, buf);
        ClientPlayNetworking.send(e.id(), buf);
    }

    @SuppressWarnings("unchecked")
    public static void sendToPlayer(ServerPlayer player, Object packet) {
        initTables();
        if (player == null) return;
        S2CEntry<Object> e = (S2CEntry<Object>) S2C.get(packet.getClass());
        if (e == null) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        e.encoder().accept(packet, buf);
        ServerPlayNetworking.send(player, e.id(), buf);
    }
}
