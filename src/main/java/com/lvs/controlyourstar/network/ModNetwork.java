package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ModNetwork {
    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, "main"))
            .networkProtocolVersion(1)
            .simpleChannel();

    private static int nextId = 0;
    private static boolean registered = false;

    private ModNetwork() {}

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ControlYourStar.MOD_ID, path));
    }

    public static <T extends CustomPacketPayload> StreamCodec<RegistryFriendlyByteBuf, T> codec(
            BiConsumer<T, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, T> decoder
    ) {
        return StreamCodec.of((buf, msg) -> encoder.accept(msg, buf), decoder::apply);
    }

    private static <T extends CustomPacketPayload> void addC2S(
            Class<T> cls, StreamCodec<RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler
    ) {
        CHANNEL.messageBuilder(cls, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> codec.encode((RegistryFriendlyByteBuf) buf, msg))
                .decoder(buf -> codec.decode((RegistryFriendlyByteBuf) buf))
                .consumerMainThread((msg, ctx) -> handler.accept(msg, ctx.getSender()))
                .add();
    }

    private static <T extends CustomPacketPayload> void addS2C(
            Class<T> cls, StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> handler
    ) {
        CHANNEL.messageBuilder(cls, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> codec.encode((RegistryFriendlyByteBuf) buf, msg))
                .decoder(buf -> codec.decode((RegistryFriendlyByteBuf) buf))
                .consumerMainThread((msg, ctx) -> handler.accept(msg))
                .add();
    }

    public static void register() {
        if (registered) return;
        registered = true;

        addC2S(C2SRequestConsoleSyncPacket.class, C2SRequestConsoleSyncPacket.STREAM_CODEC, C2SRequestConsoleSyncPacket::handleServer);
        addS2C(S2CConsoleSyncPacket.class, S2CConsoleSyncPacket.STREAM_CODEC, S2CConsoleSyncPacket::handleClient);
        addC2S(C2SRequestMapTilePacket.class, C2SRequestMapTilePacket.STREAM_CODEC, C2SRequestMapTilePacket::handleServer);
        addS2C(S2CMapTilePacket.class, S2CMapTilePacket.STREAM_CODEC, S2CMapTilePacket::handleClient);
        addC2S(C2SUpdateConsoleStatePacket.class, C2SUpdateConsoleStatePacket.STREAM_CODEC, C2SUpdateConsoleStatePacket::handleServer);
        addC2S(C2SManageWaypointPacket.class, C2SManageWaypointPacket.STREAM_CODEC, C2SManageWaypointPacket::handleServer);
        addC2S(C2SFireStrikePacket.class, C2SFireStrikePacket.STREAM_CODEC, C2SFireStrikePacket::handleServer);
        addC2S(C2SAbortStrikesPacket.class, C2SAbortStrikesPacket.STREAM_CODEC, C2SAbortStrikesPacket::handleServer);
        addS2C(S2CConsoleFeedbackPacket.class, S2CConsoleFeedbackPacket.STREAM_CODEC, S2CConsoleFeedbackPacket::handleClient);
        addC2S(C2SSatelliteCameraPacket.class, C2SSatelliteCameraPacket.STREAM_CODEC, C2SSatelliteCameraPacket::handleServer);
        addS2C(S2CSatelliteCameraPacket.class, S2CSatelliteCameraPacket.STREAM_CODEC, S2CSatelliteCameraPacket::handleClient);
        addC2S(C2SLaunchCutscenePacket.class, C2SLaunchCutscenePacket.STREAM_CODEC, C2SLaunchCutscenePacket::handleServer);
        addS2C(S2CLaunchCutscenePacket.class, S2CLaunchCutscenePacket.STREAM_CODEC, S2CLaunchCutscenePacket::handleClient);
        addC2S(C2SRequestLive3DPacket.class, C2SRequestLive3DPacket.STREAM_CODEC, C2SRequestLive3DPacket::handleServer);
        addS2C(S2CLive3DPacket.class, S2CLive3DPacket.STREAM_CODEC, S2CLive3DPacket::handleClient);
        addC2S(C2SOpenConsolePacket.class, C2SOpenConsolePacket.STREAM_CODEC, C2SOpenConsolePacket::handleServer);
        addC2S(C2SClearCooldownsPacket.class, C2SClearCooldownsPacket.STREAM_CODEC, C2SClearCooldownsPacket::handleServer);
        addS2C(S2CLaunchPolicyPacket.class, S2CLaunchPolicyPacket.STREAM_CODEC, S2CLaunchPolicyPacket::handleClient);
        addC2S(C2SUpdateLaunchPolicyPacket.class, C2SUpdateLaunchPolicyPacket.STREAM_CODEC, C2SUpdateLaunchPolicyPacket::handleServer);

        S2CWardAlertPacket.registerServer();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.send(packet, PacketDistributor.SERVER.noArg());
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        if (player != null) {
            CHANNEL.send(packet, PacketDistributor.PLAYER.with(player));
        }
    }
}
