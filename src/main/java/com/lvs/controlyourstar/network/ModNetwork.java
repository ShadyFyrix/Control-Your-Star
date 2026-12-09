package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ModNetwork {
    private static boolean commonRegistered = false;
    private static boolean clientRegistered = false;

    private ModNetwork() {
    }

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ControlYourStar.MOD_ID, path));
    }

    public static <T extends CustomPacketPayload> StreamCodec<RegistryFriendlyByteBuf, T> codec(
            BiConsumer<T, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, T> decoder
    ) {
        return StreamCodec.of((buf, msg) -> encoder.accept(msg, buf), decoder::apply);
    }

    public static void registerCommon() {
        if (commonRegistered) {
            return;
        }
        commonRegistered = true;

        // C2S payload types + server handlers
        registerC2S(C2SRequestConsoleSyncPacket.TYPE, C2SRequestConsoleSyncPacket.STREAM_CODEC, C2SRequestConsoleSyncPacket::handleServer);
        registerC2S(C2SRequestMapTilePacket.TYPE, C2SRequestMapTilePacket.STREAM_CODEC, C2SRequestMapTilePacket::handleServer);
        registerC2S(C2SUpdateConsoleStatePacket.TYPE, C2SUpdateConsoleStatePacket.STREAM_CODEC, C2SUpdateConsoleStatePacket::handleServer);
        registerC2S(C2SManageWaypointPacket.TYPE, C2SManageWaypointPacket.STREAM_CODEC, C2SManageWaypointPacket::handleServer);
        registerC2S(C2SFireStrikePacket.TYPE, C2SFireStrikePacket.STREAM_CODEC, C2SFireStrikePacket::handleServer);
        registerC2S(C2SAbortStrikesPacket.TYPE, C2SAbortStrikesPacket.STREAM_CODEC, C2SAbortStrikesPacket::handleServer);
        registerC2S(C2SSatelliteCameraPacket.TYPE, C2SSatelliteCameraPacket.STREAM_CODEC, C2SSatelliteCameraPacket::handleServer);
        registerC2S(C2SLaunchCutscenePacket.TYPE, C2SLaunchCutscenePacket.STREAM_CODEC, C2SLaunchCutscenePacket::handleServer);
        registerC2S(C2SRequestLive3DPacket.TYPE, C2SRequestLive3DPacket.STREAM_CODEC, C2SRequestLive3DPacket::handleServer);
        registerC2S(C2SOpenConsolePacket.TYPE, C2SOpenConsolePacket.STREAM_CODEC, C2SOpenConsolePacket::handleServer);
        registerC2S(C2SClearCooldownsPacket.TYPE, C2SClearCooldownsPacket.STREAM_CODEC, C2SClearCooldownsPacket::handleServer);
        registerC2S(C2SUpdateLaunchPolicyPacket.TYPE, C2SUpdateLaunchPolicyPacket.STREAM_CODEC, C2SUpdateLaunchPolicyPacket::handleServer);

        // S2C payload types
        PayloadTypeRegistry.clientboundPlay().register(S2CConsoleSyncPacket.TYPE, S2CConsoleSyncPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(S2CMapTilePacket.TYPE, S2CMapTilePacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(S2CConsoleFeedbackPacket.TYPE, S2CConsoleFeedbackPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(S2CSatelliteCameraPacket.TYPE, S2CSatelliteCameraPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(S2CLaunchCutscenePacket.TYPE, S2CLaunchCutscenePacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(S2CLive3DPacket.TYPE, S2CLive3DPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(S2CLaunchPolicyPacket.TYPE, S2CLaunchPolicyPacket.STREAM_CODEC);

        S2CWardAlertPacket.registerServer();
    }

    public static void registerClient() {
        if (clientRegistered) {
            return;
        }
        clientRegistered = true;

        registerS2C(S2CConsoleSyncPacket.TYPE, S2CConsoleSyncPacket::handleClient);
        registerS2C(S2CMapTilePacket.TYPE, S2CMapTilePacket::handleClient);
        registerS2C(S2CConsoleFeedbackPacket.TYPE, S2CConsoleFeedbackPacket::handleClient);
        registerS2C(S2CSatelliteCameraPacket.TYPE, S2CSatelliteCameraPacket::handleClient);
        registerS2C(S2CLaunchCutscenePacket.TYPE, S2CLaunchCutscenePacket::handleClient);
        registerS2C(S2CLive3DPacket.TYPE, S2CLive3DPacket::handleClient);
        registerS2C(S2CLaunchPolicyPacket.TYPE, S2CLaunchPolicyPacket::handleClient);
    }

    private static <T extends CustomPacketPayload> void registerC2S(
            CustomPacketPayload.Type<T> type,
            StreamCodec<RegistryFriendlyByteBuf, T> codec,
            BiConsumer<T, ServerPlayer> handler
    ) {
        PayloadTypeRegistry.serverboundPlay().register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handler.accept(payload, player));
        });
    }

    private static <T extends CustomPacketPayload> void registerS2C(
            CustomPacketPayload.Type<T> type,
            java.util.function.Consumer<T> handler
    ) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) ->
                context.client().execute(() -> handler.accept(payload)));
    }

    public static void sendToServer(CustomPacketPayload packet) {
        ClientPlayNetworking.send(packet);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload packet) {
        if (player != null) {
            ServerPlayNetworking.send(player, packet);
        }
    }
}
