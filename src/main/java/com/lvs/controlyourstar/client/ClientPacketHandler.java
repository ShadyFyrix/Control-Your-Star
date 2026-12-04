package com.lvs.controlyourstar.client;

import com.lvs.controlyourstar.client.camera.ClientSatelliteCamera;
import com.lvs.controlyourstar.client.cutscene.ClientLaunchCutscene;
import com.lvs.controlyourstar.client.render.Console3DFeedRenderer;
import com.lvs.controlyourstar.network.S2CConsoleFeedbackPacket;
import com.lvs.controlyourstar.network.S2CConsoleSyncPacket;
import com.lvs.controlyourstar.network.S2CLaunchCutscenePacket;
import com.lvs.controlyourstar.network.S2CLaunchPolicyPacket;
import com.lvs.controlyourstar.network.S2CLive3DPacket;
import com.lvs.controlyourstar.network.S2CMapTilePacket;
import com.lvs.controlyourstar.network.S2CSatelliteCameraPacket;

public final class ClientPacketHandler {
    private ClientPacketHandler() {
    }

    public static void handleSync(S2CConsoleSyncPacket pkt) {
        ClientConsoleState.applySync(pkt);
    }

    public static void handleMapTile(S2CMapTilePacket pkt) {
        ClientConsoleState.mapCache().updateFromPacket(pkt);
    }

    public static void handleFeedback(S2CConsoleFeedbackPacket pkt) {
        ClientConsoleState.applyFeedback(pkt);
    }

    public static void handleSatelliteCamera(S2CSatelliteCameraPacket pkt) {
        ClientSatelliteCamera.applyServerState(pkt);
    }

    public static void handleLaunchCutscene(S2CLaunchCutscenePacket pkt) {
        ClientLaunchCutscene.handleServerPacket(pkt);
    }

    public static void handleLive3D(S2CLive3DPacket pkt) {
        Console3DFeedRenderer.acceptSnapshot(pkt);
    }

    public static void handleLaunchPolicy(S2CLaunchPolicyPacket pkt) {
        ClientConsoleState.applyLaunchPolicy(pkt);
        ClientRimulibIntegration.onLaunchPolicySynced(pkt);
    }
}
