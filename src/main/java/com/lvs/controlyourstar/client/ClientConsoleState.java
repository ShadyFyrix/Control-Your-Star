package com.lvs.controlyourstar.client;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.network.S2CConsoleFeedbackPacket;
import com.lvs.controlyourstar.network.S2CConsoleSyncPacket;
import com.lvs.controlyourstar.network.S2CLaunchPolicyPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Collections;
import java.util.List;

/**
 * Holds client-side synchronized tactical console data, skill metadata, cooldowns, and map cache.
 */
public final class ClientConsoleState {
    private static BlockPos syncedPos;
    private static List<TssBridge.SkillMetadata> skills = Collections.emptyList();
    private static int[] cooldowns = new int[0];
    private static long lastCooldownSyncMs = 0L;
    private static List<S2CConsoleSyncPacket.ActiveStrikeDto> activeStrikes = Collections.emptyList();
    private static boolean allowGravitia = false;
    private static boolean requireRemote = true;
    private static boolean strikeActiveLocked = false;
    private static int policyCooldownSeconds = 0;
    private static boolean policyPerSkillScope = false;
    private static boolean policyBlockWhileStrikeActive = false;
    private static boolean policyApplyInCreative = true;

    private static Component feedbackMessage = Component.empty();
    private static boolean feedbackSuccess = true;
    private static long feedbackExpiresAtMs = 0L;
    private static int syncVersion = 0;

    private static final ClientMapCache MAP_CACHE = new ClientMapCache();

    private ClientConsoleState() {
    }

    public static ClientMapCache mapCache() {
        return MAP_CACHE;
    }

    public static int getSyncVersion() {
        return syncVersion;
    }

    public static void applySync(S2CConsoleSyncPacket pkt) {
        syncedPos = pkt.pos();
        skills = pkt.skills();
        cooldowns = pkt.cooldowns();
        lastCooldownSyncMs = System.currentTimeMillis();
        activeStrikes = pkt.activeStrikes();
        allowGravitia = pkt.allowGravitia();
        requireRemote = pkt.requireRemote();
        strikeActiveLocked = pkt.strikeActiveLocked();
        syncVersion++;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(pkt.pos()) instanceof OrbitalConsoleBlockEntity console) {
            console.updateState(
                    pkt.targetX(),
                    pkt.targetY(),
                    pkt.targetZ(),
                    pkt.autoSurfaceY(),
                    pkt.selectedSkillIndex(),
                    pkt.power(),
                    pkt.damage(),
                    pkt.speed(),
                    pkt.width(),
                    pkt.color(),
                    pkt.filmsForAll(),
                    pkt.armed(),
                    pkt.breakBlocks(),
                    pkt.eraseAll()
            );
            // Replace waypoints & logs on client mirror via reflection-free helper
            console.loadClientMirrorLists(pkt.waypoints(), pkt.logs());
        }
    }

    public static void applyLaunchPolicy(S2CLaunchPolicyPacket pkt) {
        policyCooldownSeconds = Math.max(0, pkt.cooldownSeconds());
        policyPerSkillScope = pkt.perSkillScope();
        policyBlockWhileStrikeActive = pkt.blockWhileStrikeActive();
        policyApplyInCreative = pkt.applyInCreative();
        if (!policyBlockWhileStrikeActive) {
            strikeActiveLocked = false;
        }
        if (pkt.noteKey() != null && !pkt.noteKey().isBlank()) {
            showFeedback(!pkt.noteError(), Component.translatable(pkt.noteKey()));
        }
        syncVersion++;
    }

    public static void applyFeedback(S2CConsoleFeedbackPacket pkt) {
        feedbackSuccess = pkt.success();
        feedbackMessage = pkt.arg().isEmpty()
                ? Component.translatable(pkt.messageKey())
                : Component.translatable(pkt.messageKey(), pkt.arg());
        feedbackExpiresAtMs = System.currentTimeMillis() + 5000L;
    }

    public static void showFeedback(boolean success, Component message) {
        feedbackSuccess = success;
        feedbackMessage = message != null ? message : Component.empty();
        feedbackExpiresAtMs = System.currentTimeMillis() + 5000L;
    }

    public static List<TssBridge.SkillMetadata> getSkills() {
        if (skills.isEmpty()) {
            try {
                skills = TssBridge.getSkillMetadataList();
            } catch (Throwable ignored) {
            }
        }
        return skills;
    }

    public static TssBridge.SkillMetadata findSkillByIndex(int skillIndex) {
        for (TssBridge.SkillMetadata s : skills) {
            if (s.index() == skillIndex) {
                return s;
            }
        }
        return skills.isEmpty() ? null : skills.get(0);
    }

    public static int getRemainingCooldownTicks(int skillIndex) {
        int listPos = -1;
        for (int i = 0; i < skills.size(); i++) {
            if (skills.get(i).index() == skillIndex) {
                listPos = i;
                break;
            }
        }
        if (listPos < 0 && skillIndex >= 0 && skillIndex < cooldowns.length) {
            listPos = skillIndex;
        }
        if (listPos < 0 || listPos >= cooldowns.length) {
            return 0;
        }
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - lastCooldownSyncMs);
        int elapsedTicks = (int) (elapsedMs / 50L);
        return Math.max(0, cooldowns[listPos] - elapsedTicks);
    }

    public static boolean isStrikeActiveLocked() {
        return strikeActiveLocked;
    }

    public static int getPolicyCooldownSeconds() {
        return policyCooldownSeconds;
    }

    public static boolean isPolicyPerSkillScope() {
        return policyPerSkillScope;
    }

    public static boolean isPolicyBlockWhileStrikeActive() {
        return policyBlockWhileStrikeActive;
    }

    public static boolean isPolicyApplyInCreative() {
        return policyApplyInCreative;
    }

    public static List<S2CConsoleSyncPacket.ActiveStrikeDto> getActiveStrikes() {
        return activeStrikes;
    }

    public static boolean isAllowGravitia() {
        return allowGravitia;
    }

    public static boolean isRequireRemote() {
        return requireRemote;
    }

    public static BlockPos getSyncedPos() {
        return syncedPos;
    }

    public static Component getFeedbackMessage() {
        if (System.currentTimeMillis() > feedbackExpiresAtMs) {
            return Component.empty();
        }
        return feedbackMessage;
    }

    public static boolean isFeedbackSuccess() {
        return feedbackSuccess;
    }
}
