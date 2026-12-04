package com.lvs.controlyourstar.network;

import com.lvs.controlyourstar.ControlYourStar;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ControlYourStar.MOD_ID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    private static int nextId = 0;

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(C2SRequestConsoleSyncPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SRequestConsoleSyncPacket::encode)
                .decoder(C2SRequestConsoleSyncPacket::decode)
                .consumerMainThread(C2SRequestConsoleSyncPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CConsoleSyncPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CConsoleSyncPacket::encode)
                .decoder(S2CConsoleSyncPacket::decode)
                .consumerMainThread(S2CConsoleSyncPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SRequestMapTilePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SRequestMapTilePacket::encode)
                .decoder(C2SRequestMapTilePacket::decode)
                .consumerMainThread(C2SRequestMapTilePacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CMapTilePacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CMapTilePacket::encode)
                .decoder(S2CMapTilePacket::decode)
                .consumerMainThread(S2CMapTilePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SUpdateConsoleStatePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SUpdateConsoleStatePacket::encode)
                .decoder(C2SUpdateConsoleStatePacket::decode)
                .consumerMainThread(C2SUpdateConsoleStatePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SManageWaypointPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SManageWaypointPacket::encode)
                .decoder(C2SManageWaypointPacket::decode)
                .consumerMainThread(C2SManageWaypointPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SFireStrikePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SFireStrikePacket::encode)
                .decoder(C2SFireStrikePacket::decode)
                .consumerMainThread(C2SFireStrikePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SAbortStrikesPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SAbortStrikesPacket::encode)
                .decoder(C2SAbortStrikesPacket::decode)
                .consumerMainThread(C2SAbortStrikesPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CConsoleFeedbackPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CConsoleFeedbackPacket::encode)
                .decoder(S2CConsoleFeedbackPacket::decode)
                .consumerMainThread(S2CConsoleFeedbackPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SSatelliteCameraPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SSatelliteCameraPacket::encode)
                .decoder(C2SSatelliteCameraPacket::decode)
                .consumerMainThread(C2SSatelliteCameraPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CSatelliteCameraPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CSatelliteCameraPacket::encode)
                .decoder(S2CSatelliteCameraPacket::decode)
                .consumerMainThread(S2CSatelliteCameraPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SLaunchCutscenePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SLaunchCutscenePacket::encode)
                .decoder(C2SLaunchCutscenePacket::decode)
                .consumerMainThread(C2SLaunchCutscenePacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CLaunchCutscenePacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CLaunchCutscenePacket::encode)
                .decoder(S2CLaunchCutscenePacket::decode)
                .consumerMainThread(S2CLaunchCutscenePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SRequestLive3DPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SRequestLive3DPacket::encode)
                .decoder(C2SRequestLive3DPacket::decode)
                .consumerMainThread(C2SRequestLive3DPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CLive3DPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CLive3DPacket::encode)
                .decoder(S2CLive3DPacket::decode)
                .consumerMainThread(S2CLive3DPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SOpenConsolePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SOpenConsolePacket::encode)
                .decoder(C2SOpenConsolePacket::decode)
                .consumerMainThread(C2SOpenConsolePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SClearCooldownsPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SClearCooldownsPacket::encode)
                .decoder(C2SClearCooldownsPacket::decode)
                .consumerMainThread(C2SClearCooldownsPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CLaunchPolicyPacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CLaunchPolicyPacket::encode)
                .decoder(S2CLaunchPolicyPacket::decode)
                .consumerMainThread(S2CLaunchPolicyPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SUpdateLaunchPolicyPacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SUpdateLaunchPolicyPacket::encode)
                .decoder(C2SUpdateLaunchPolicyPacket::decode)
                .consumerMainThread(C2SUpdateLaunchPolicyPacket::handle)
                .add();

        S2CWardAlertPacket.registerServer();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
