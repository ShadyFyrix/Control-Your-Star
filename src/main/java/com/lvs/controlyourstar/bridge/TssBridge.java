package com.lvs.controlyourstar.bridge;

import com.lvs.controlyourstar.ControlYourStar;
import com.lvs.controlyourstar.config.LaunchCooldownTracker;
import com.lvs.controlyourstar.config.ModConfig;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import com.lvs.controlyourstar.map.WardRadarMath;
import com.lvs.controlyourstar.network.S2CMapTilePacket;
import com.mojang.logging.LogUtils;
import cyou.rimuru.rimulib.mc1211.api.SkillApi;
import cyou.rimuru.rimulib.mc1211.api.WardApi;
import cyou.rimuru.rimulib.mc1211.bulwark.Bulwark;
import cyou.rimuru.rimulib.mc1211.bulwark.Shape;
import cyou.rimuru.rimulib.mc1211.bulwark.Threat;
import cyou.rimuru.rimulib.mc1211.bulwark.Ward;
import cyou.rimuru.rimulib.mc1211.skill.Power;
import cyou.rimuru.rimulib.mc1211.skill.Skill;
import cyou.rimuru.rimulib.mc1211.skill.SkillSet;
import cyou.rimuru.rimulib.mc1211.skill.Tuning;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Single integration bridge between Control Your Star, Rimulib, and The Shooting Star (Demo).
 */
public final class TssBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String TSS_NAMESPACE = "shooting_star_demo";
    public static final ResourceLocation STELLAR_REMOTE_ID = ResourceLocation.fromNamespaceAndPath(TSS_NAMESPACE, "stellar_remote");

    private static volatile boolean handlesResolved = false;
    private static MethodHandle castSkillHandle;
    private static MethodHandle playerCooldownArrayHandle;
    private static MethodHandle abortAllStrikesHandle;
    private static MethodHandle stopAllTssHandle;
    private static MethodHandle findActiveStrikeHandle;
    private static Class<?> skillEnumClass;

    // Optional zero-dependency reflection probes for third-party Rimulib addons
    private static java.lang.reflect.Method solarFlareFlyingMethod;
    private static java.lang.reflect.Field metalStarActiveMapField;
    private static java.lang.reflect.Method saSpellRunningMethod;

    private static final Pattern NUMBER_TOKEN_PATTERN = Pattern.compile("\\d+");

    private static final List<ActiveStrike> ACTIVE_STRIKES = new ArrayList<>();

    public record SkillMetadata(
            int index,
            String id,
            String tier,
            String title,
            int color,
            boolean colorPicker,
            int cooldownTicks,
            int durationTicks,
            float powerMin,
            float powerMax,
            float powerInitial,
            boolean powerFactor,
            float powerBlocks,
            boolean powerEndless,
            String powerKey,
            float warnAbove,
            boolean hasWidth,
            float widthMin,
            float widthMax,
            float widthInitial,
            boolean powerSliders,
            boolean speedSlider,
            float speedMin,
            float speedMax,
            float speedInitial,
            float[] damageSteps,
            boolean isGravitia,
            String selectWarning,
            float warnWidthAbove,
            boolean erasureAllowed
    ) {
        public SkillMetadata(
                int index,
                String id,
                String tier,
                String title,
                int color,
                boolean colorPicker,
                int cooldownTicks,
                int durationTicks,
                float powerMin,
                float powerMax,
                float powerInitial,
                boolean powerFactor,
                float powerBlocks,
                boolean powerEndless,
                String powerKey,
                float warnAbove,
                boolean hasWidth,
                float widthMin,
                float widthMax,
                float widthInitial,
                boolean powerSliders,
                boolean speedSlider,
                float speedMin,
                float speedMax,
                float speedInitial,
                float[] damageSteps,
                boolean isGravitia
        ) {
            this(index, id, tier, title, color, colorPicker, cooldownTicks, durationTicks,
                    powerMin, powerMax, powerInitial, powerFactor, powerBlocks, powerEndless, powerKey, warnAbove,
                    hasWidth, widthMin, widthMax, widthInitial, powerSliders, speedSlider,
                    speedMin, speedMax, speedInitial, damageSteps, isGravitia, "", 0.0f, true);
        }
        public float estimateBlastRadius(float powerValue) {
            if (powerBlocks > 0.0f) {
                if (powerFactor) {
                    return Math.max(1.0f, powerBlocks * powerValue);
                }
                return Math.max(1.0f, powerValue);
            }
            return Math.max(8.0f, powerValue * 16.0f);
        }

        public float powerPosition(float value) {
            if (powerMax <= powerMin + 1.0e-5f) {
                return 0.5f;
            }
            float clamped = Math.max(powerMin, Math.min(powerMax, value));
            if (powerMin > 0.0f && powerMax > powerMin * 4.0f) {
                double num = Math.log(clamped / powerMin);
                double den = Math.log(powerMax / powerMin);
                if (den > 1.0e-6) {
                    return (float) Math.max(0.0, Math.min(1.0, num / den));
                }
            }
            return (clamped - powerMin) / (powerMax - powerMin);
        }

        public float powerFromPosition(float norm) {
            float t = Math.max(0.0f, Math.min(1.0f, norm));
            if (powerMax <= powerMin + 1.0e-5f) {
                return powerMin;
            }
            float raw;
            if (powerMin > 0.0f && powerMax > powerMin * 4.0f) {
                raw = (float) (powerMin * Math.pow(powerMax / powerMin, t));
            } else {
                raw = powerMin + t * (powerMax - powerMin);
            }
            if (!powerFactor && powerBlocks > 0.0f && powerMax > 20.0f) {
                raw = Math.round(raw);
            }
            return Math.max(powerMin, Math.min(powerMax, raw));
        }

        public float stepPower(float current, int dir) {
            float nextNorm = Math.max(0.0f, Math.min(1.0f, powerPosition(current) + dir * 0.08f));
            float stepped = powerFromPosition(nextNorm);
            if (!powerFactor && powerBlocks > 0.0f && Math.abs(stepped - current) < 1.0f) {
                stepped = Math.max(powerMin, Math.min(powerMax, current + dir));
            }
            return stepped;
        }
    }

    public record ActiveStrike(
            BlockPos consolePos,
            String dimension,
            String skillId,
            String skillTitle,
            int color,
            int targetX,
            int targetY,
            int targetZ,
            float radiusBlocks,
            long startGameTime,
            int estimatedDurationTicks
    ) {
        public int remainingTicks(long now) {
            long elapsed = Math.max(0L, now - startGameTime);
            return (int) Math.max(0L, estimatedDurationTicks - elapsed);
        }
    }

    public record FireResult(boolean success, String messageKey, String arg, int durationTicks) {
        public static FireResult ok(String title, int durationTicks) {
            return new FireResult(true, "message.control_your_star.launch_ok", title, durationTicks);
        }

        public static FireResult fail(String key, String arg) {
            return new FireResult(false, key, arg, 0);
        }

        public static FireResult fail(String key) {
            return fail(key, "");
        }
    }

    private TssBridge() {
    }

    public static boolean isStellarRemote(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        return STELLAR_REMOTE_ID.equals(key);
    }

    public static List<Skill> getSkills() {
        List<SkillSet> sets = SkillApi.sets(TSS_NAMESPACE);
        List<Skill> result = new ArrayList<>();
        for (SkillSet set : sets) {
            if (!set.hidden) {
                result.addAll(set.skills);
            }
        }
        return result;
    }

    public static Skill getSkill(int index) {
        if (index < 0) {
            return null;
        }
        return SkillApi.byIndex(TSS_NAMESPACE, index);
    }

    public static int findGravitiaSkillIndex() {
        for (Skill skill : getSkills()) {
            if ("gravitia".equalsIgnoreCase(skill.id())) {
                return SkillApi.index(skill);
            }
        }
        return -1;
    }

    public static List<SkillMetadata> getSkillMetadataList() {
        List<Skill> skills = getSkills();
        List<SkillMetadata> list = new ArrayList<>(skills.size());
        for (Skill skill : skills) {
            int globalIndex = SkillApi.index(skill);
            Tuning.Limits limits = SkillApi.limits(skill);
            if (limits == null) {
                limits = Tuning.Limits.NONE;
            }
            Power power = Tuning.power(skill, limits);
            Power width = Tuning.width(skill, limits);
            Power speed = Tuning.speed(skill, limits);
            float[] steps = Tuning.steps(skill, limits);
            Tuning initial = SkillApi.tuning(skill);
            float pInit = power != null ? power.clamp(initial.power()) : initial.power();
            float wInit = width != null ? width.clamp(initial.width()) : initial.width();
            float sInit = speed != null ? speed.clamp(initial.speed()) : initial.speed();
            String selWarn = skill.selectWarning();

            list.add(new SkillMetadata(
                    globalIndex,
                    skill.id(),
                    skill.tier(),
                    skill.title(),
                    skill.color(),
                    skill.colorPicker(),
                    skill.cooldown(),
                    skill.duration(),
                    power != null ? power.min() : 1.0f,
                    power != null ? power.max() : 1.0f,
                    pInit,
                    power != null && power.factor(),
                    power != null ? power.blocks() : 0.0f,
                    power != null && power.endless(),
                    skill.powerKey(),
                    skill.warnAbove(),
                    width != null,
                    width != null ? width.min() : 1.0f,
                    width != null ? width.max() : 1.0f,
                    wInit,
                    skill.powerSliders(),
                    skill.speedSlider(),
                    speed != null ? speed.min() : 0.25f,
                    speed != null ? speed.max() : 4.0f,
                    sInit,
                    steps != null ? steps : new float[]{20f, 100f, Tuning.INFINITE},
                    "gravitia".equalsIgnoreCase(skill.id()),
                    selWarn != null ? selWarn : "",
                    skill.warnWidthAbove(),
                    limits.erasure()
            ));
        }
        return list;
    }

    public static boolean clearCooldowns(ServerPlayer operator) {
        if (operator == null || (!operator.isCreative() && !operator.hasPermissions(2))) {
            return false;
        }
        SkillApi.clearCooldowns(operator, TSS_NAMESPACE);
        LaunchCooldownTracker.clearPlayer(operator.getUUID());
        return true;
    }

    public static int[] getCooldowns(ServerPlayer player, List<SkillMetadata> metadata) {
        int[] cds = new int[metadata.size()];
        boolean applyCustom = player != null && (!player.isCreative() || ModConfig.APPLY_COOLDOWN_IN_CREATIVE.get());
        int configuredTicks = ModConfig.clampCooldownSeconds(ModConfig.COOLDOWN_SECONDS.get()) * 20;
        ModConfig.CooldownScope scope = ModConfig.COOLDOWN_SCOPE.get();
        long nowTick = player != null ? player.serverLevel().getGameTime() : 0L;
        for (int i = 0; i < metadata.size(); i++) {
            int skillIndex = metadata.get(i).index();
            Skill skill = getSkill(skillIndex);
            int tssCd = skill != null ? Math.max(0, SkillApi.cooldown(player, skill)) : 0;
            int customCd = applyCustom
                    ? LaunchCooldownTracker.getRemainingTicks(player.getUUID(), skillIndex, nowTick, configuredTicks, scope)
                    : 0;
            cds[i] = Math.max(tssCd, customCd);
        }
        return cds;
    }

    public static String findAnyActiveStrikeTitle(ServerLevel level, UUID excludeLaunchPlayerId) {
        ensureHandles();
        if (level == null) {
            return null;
        }
        List<Skill> allSkills = getSkills();
        for (ServerPlayer player : level.players()) {
            UUID playerId = player.getUUID();
            for (Skill skill : allSkills) {
                if (isStrikeActiveFor(skill, playerId)) {
                    return skill.title();
                }
            }
        }
        if (LaunchCutsceneManager.hasOtherActiveLaunch(level, excludeLaunchPlayerId)) {
            return "Orbital Strike";
        }
        return null;
    }

    public static boolean isLaunchBlockedByActiveStrike(ServerPlayer operator) {
        if (operator == null || !ModConfig.BLOCK_WHILE_STRIKE_ACTIVE.get()) {
            return false;
        }
        if (operator.isCreative() && !ModConfig.APPLY_COOLDOWN_IN_CREATIVE.get()) {
            return false;
        }
        return findAnyActiveStrikeTitle(operator.serverLevel(), operator.getUUID()) != null;
    }

    public static FireResult validateBeforeLaunch(
            ServerPlayer operator,
            BlockPos consolePos,
            int skillIndex,
            int targetX,
            int targetY,
            int targetZ,
            boolean confirmGravitia
    ) {
        ensureHandles();
        if (castSkillHandle == null) {
            return FireResult.fail("message.control_your_star.bridge_unavailable");
        }

        Skill skill = getSkill(skillIndex);
        if (skill == null) {
            return FireResult.fail("message.control_your_star.invalid_skill");
        }

        boolean isGravitia = "gravitia".equalsIgnoreCase(skill.id());
        if (isGravitia) {
            if (!ModConfig.ALLOW_GRAVITIA_FROM_CONSOLE.get()) {
                return FireResult.fail("message.control_your_star.gravitia_locked");
            }
            if (!confirmGravitia) {
                return FireResult.fail("message.control_your_star.gravitia_confirm");
            }
        }

        ServerLevel level = operator.serverLevel();
        if (!level.getWorldBorder().isWithinBounds(targetX, targetZ)) {
            return FireResult.fail("message.control_your_star.out_of_border");
        }

        int maxRange = ModConfig.MAX_STRIKE_RANGE.get();
        if (maxRange > 0 && !isGravitia) {
            double dx = targetX - consolePos.getX();
            double dz = targetZ - consolePos.getZ();
            if (dx * dx + dz * dz > (double) maxRange * (double) maxRange) {
                return FireResult.fail("message.control_your_star.out_of_range", Integer.toString(maxRange));
            }
        }

        boolean applyCustomPolicy = !operator.isCreative() || ModConfig.APPLY_COOLDOWN_IN_CREATIVE.get();
        if (applyCustomPolicy && ModConfig.BLOCK_WHILE_STRIKE_ACTIVE.get()) {
            String activeTitle = findAnyActiveStrikeTitle(level, operator.getUUID());
            if (activeTitle != null) {
                return FireResult.fail("message.control_your_star.strike_in_progress", activeTitle);
            }
        }

        int tssCd = SkillApi.cooldown(operator, skill);
        int configuredTicks = ModConfig.clampCooldownSeconds(ModConfig.COOLDOWN_SECONDS.get()) * 20;
        int customCd = applyCustomPolicy
                ? LaunchCooldownTracker.getRemainingTicks(
                        operator.getUUID(), skillIndex, level.getGameTime(), configuredTicks, ModConfig.COOLDOWN_SCOPE.get())
                : 0;
        int remainingCd = Math.max(tssCd, customCd);
        if (remainingCd > 0) {
            return FireResult.fail("message.control_your_star.on_cooldown", Integer.toString((remainingCd + 19) / 20));
        }

        if (isStrikeActiveFor(skill, operator.getUUID())) {
            return FireResult.fail("message.control_your_star.already_active", skill.title());
        }

        int estTicks = estimateStrikeDurationTicks(skill.id(), skill.duration(), 1.0f);
        return FireResult.ok(skill.title(), estTicks);
    }

    /**
     * Pure duration estimator: TSS SS-06 Gravitia reports raw duration = 0 even though its
     * planetary sequence runs 648..2118 ticks (32.4s..105.9s). Return a safe upper bound so
     * server/client launch cutscenes never time out mid-sequence.
     */
    public static int estimateStrikeDurationTicks(String skillId, int rawDurationTicks, float speed) {
        if ("gravitia".equalsIgnoreCase(skillId) || rawDurationTicks <= 0) {
            return 2160;
        }
        return Math.max(40, Math.round(rawDurationTicks / Math.max(0.1f, speed)));
    }

    public static boolean isStrikeActive(int skillIndex, UUID playerUuid) {
        ensureHandles();
        return isStrikeActiveFor(getSkill(skillIndex), playerUuid);
    }

    public static boolean canTrackStrikeActive(int skillIndex) {
        ensureHandles();
        return canTrackStrikeActiveFor(getSkill(skillIndex));
    }

    public static boolean warnWardsBeforeStrike(
            ServerLevel level,
            int skillIndex,
            int tx,
            int ty,
            int tz,
            float powerValue,
            int color,
            int leadTicks,
            int durationTicks
    ) {
        if (level == null) {
            return false;
        }
        Skill skill = getSkill(skillIndex);
        if (skill == null) {
            return false;
        }
        Threat.Kind kind = switch (skill.id().toLowerCase(Locale.ROOT)) {
            case "railgun", "gungnir" -> Threat.Kind.BOLT;
            case "meteor" -> Threat.Kind.FALLING;
            case "severance" -> Threat.Kind.CUT;
            default -> Threat.Kind.COLUMN;
        };
        double radius = estimateSkillRadius(skill, powerValue);
        int argb = 0xFF000000 | (color & 0x00FFFFFF);
        return WardApi.warn(
                level,
                ControlYourStar.MOD_ID,
                kind,
                new Vec3(tx + 0.5, ty, tz + 0.5),
                radius,
                argb,
                Math.max(1, leadTicks),
                Math.max(20, durationTicks)
        );
    }

    public static boolean isShelteredByWard(ServerLevel level, double x, double y, double z) {
        if (level == null) {
            return false;
        }
        return Bulwark.shelters(level, new Vec3(x, y, z));
    }

    public static List<S2CMapTilePacket.WardBlip> collectRadarWards(
            ServerLevel level,
            int minWx,
            int maxWx,
            int minWz,
            int maxWz
    ) {
        if (level == null) {
            return List.of();
        }
        List<Ward> activeWards = Bulwark.wards(level);
        if (activeWards == null || activeWards.isEmpty()) {
            return List.of();
        }
        List<S2CMapTilePacket.WardBlip> result = new ArrayList<>();
        for (Ward w : activeWards) {
            if (w == null || w.lowered()) {
                continue;
            }
            Vec3 c = w.centre();
            if (c == null) {
                continue;
            }
            boolean holding = w.holding();
            float radius;
            if (holding && w.held() != null && !w.held().isEmpty()) {
                Shape s = w.held().get(0);
                if (s instanceof Shape.Dome d) {
                    radius = (float) d.radius();
                } else if (s instanceof Shape.Bowl b) {
                    radius = (float) b.radius();
                } else if (s instanceof Shape.Wall wl) {
                    radius = (float) Math.max(wl.halfWidth(), wl.depth());
                } else if (s instanceof Shape.Everywhere) {
                    radius = 512.0f;
                } else {
                    radius = (float) Math.min(128.0, Math.max(8.0, w.senseRadius()));
                }
            } else {
                radius = (float) Math.min(128.0, Math.max(8.0, w.senseRadius()));
            }
            if (!WardRadarMath.intersectsBounds(c.x, c.z, radius, minWx, maxWx, minWz, maxWz)) {
                continue;
            }
            result.add(new S2CMapTilePacket.WardBlip(
                    (int) Math.floor(c.x),
                    (int) Math.floor(c.y),
                    (int) Math.floor(c.z),
                    radius,
                    holding
            ));
            if (result.size() >= 16) {
                break;
            }
        }
        return result;
    }

    private static float estimateSkillRadius(Skill skill, float powerValue) {
        Power p = Tuning.power(skill);
        return (p != null && p.blocks() > 0)
                ? (p.factor() ? p.blocks() * powerValue : powerValue)
                : Math.max(8.0f, powerValue * 16.0f);
    }

    public static FireResult fireRemoteStrike(
            ServerPlayer operator,
            BlockPos consolePos,
            int skillIndex,
            int targetX,
            int targetY,
            int targetZ,
            boolean autoSurfaceY,
            float power,
            float damage,
            float speed,
            float width,
            boolean filmsForAll,
            int color,
            boolean confirmGravitia,
            boolean breakBlocks,
            boolean eraseAll
    ) {
        FireResult validation = validateBeforeLaunch(operator, consolePos, skillIndex, targetX, targetY, targetZ, confirmGravitia);
        if (!validation.success()) {
            return validation;
        }

        Skill skill = getSkill(skillIndex);
        ServerLevel level = operator.serverLevel();
        SkillApi.forceKill(TSS_NAMESPACE, eraseAll);
        float reqDamage = eraseAll ? Tuning.INFINITE : damage;
        Tuning clamped = SkillApi.clamp(new Tuning(power, reqDamage, speed, width), skill, SkillApi.limits(skill));
        float effectiveDamage = eraseAll ? Tuning.INFINITE : clamped.damage();
        boolean effectiveFilmsForAll = filmsForAll || SkillApi.filmsForAll(operator, TSS_NAMESPACE);
        double wx = targetX + 0.5;
        double wy = targetY;
        double wz = targetZ + 0.5;

        int estTicks = estimateStrikeDurationTicks(skill.id(), skill.duration(), clamped.speed());
        float radius = estimateSkillRadius(skill, clamped.power());

        if (!breakBlocks) {
            double safeRadius = Math.max(128.0, radius * 1.8 + 128.0);
            NoBreakZoneTracker.registerZone(level, wx, wz, safeRadius, Math.max(800, estTicks + 600));
        }

        long[] cdArr = null;
        int globalSkillIdx = SkillApi.index(skill);
        long gameTime = level.getGameTime();
        long prevStamp = 0L;
        boolean armedStampSentinel = false;
        if (playerCooldownArrayHandle != null && globalSkillIdx >= 0) {
            try {
                cdArr = (long[]) playerCooldownArrayHandle.invokeExact(operator);
                if (cdArr != null && globalSkillIdx < cdArr.length && cdArr[globalSkillIdx] <= gameTime) {
                    prevStamp = cdArr[globalSkillIdx];
                    cdArr[globalSkillIdx] = Long.MIN_VALUE;
                    armedStampSentinel = true;
                }
            } catch (Throwable ignored) {
                cdArr = null;
            }
        }

        RemoteCastContext.TargetOverride override = new RemoteCastContext.TargetOverride(wx, wy, wz, autoSurfaceY);
        try {
            RemoteCastContext.withRemoteTarget(override, () -> {
                try {
                    castSkillHandle.invokeExact(
                            operator,
                            skillIndex,
                            clamped.power(),
                            effectiveDamage,
                            clamped.speed(),
                            clamped.width(),
                            effectiveFilmsForAll,
                            color
                    );
                } catch (Throwable t) {
                    throw new RuntimeException(t);
                }
            });
        } catch (Throwable t) {
            if (armedStampSentinel && cdArr != null && globalSkillIdx < cdArr.length && cdArr[globalSkillIdx] == Long.MIN_VALUE) {
                cdArr[globalSkillIdx] = prevStamp;
            }
            ControlYourStar.RIMU_MOD.log().warn("Remote orbital strike error for {} ({}) at ({}, {}, {}): {}",
                    operator.getGameProfile().getName(), skill.id(), targetX, targetY, targetZ, t.getMessage());
            LOGGER.error("Failed to fire remote orbital strike {} at ({}, {}, {})", skill.id(), targetX, targetY, targetZ, t);
            return FireResult.fail("message.control_your_star.cast_error");
        }

        boolean launched;
        if (armedStampSentinel && cdArr != null && globalSkillIdx < cdArr.length) {
            if (cdArr[globalSkillIdx] >= gameTime) {
                launched = true;
            } else {
                if (cdArr[globalSkillIdx] == Long.MIN_VALUE) {
                    cdArr[globalSkillIdx] = prevStamp;
                }
                launched = isStrikeActiveFor(skill, operator.getUUID());
            }
        } else {
            launched = isStrikeActiveFor(skill, operator.getUUID())
                    || (!operator.isCreative() && SkillApi.cooldown(operator, skill) > 0);
        }
        if (!launched) {
            LOGGER.warn("Strike {} rejected for {} at ({}, {}, {})",
                    skill.id(), operator.getGameProfile().getName(), targetX, targetY, targetZ);
            ControlYourStar.RIMU_MOD.log().warn("Strike {} rejected for {} at ({}, {}, {})",
                    skill.id(), operator.getGameProfile().getName(), targetX, targetY, targetZ);
            return FireResult.fail("message.control_your_star.cast_rejected");
        }

        LOGGER.info("Authorized {} strike ({}) [break={}, eraseAll={}] at ({}, {}, {}) by {}",
                skill.title(), skill.id(), breakBlocks, eraseAll, targetX, targetY, targetZ, operator.getGameProfile().getName());
        ControlYourStar.RIMU_MOD.log().info("Authorized {} strike ({}) [break={}, eraseAll={}] at ({}, {}, {}) by {}",
                skill.title(), skill.id(), breakBlocks, eraseAll, targetX, targetY, targetZ, operator.getGameProfile().getName());

        LaunchCooldownTracker.recordLaunch(operator.getUUID(), skillIndex, level.getGameTime());

        synchronized (ACTIVE_STRIKES) {
            ACTIVE_STRIKES.add(new ActiveStrike(
                    consolePos.immutable(),
                    level.dimension().location().toString(),
                    skill.id(),
                    skill.title(),
                    color != 0 ? color : skill.color(),
                    targetX,
                    targetY,
                    targetZ,
                    radius,
                    level.getGameTime(),
                    estTicks
            ));
        }

        return FireResult.ok(skill.title(), estTicks);
    }

    public static int parseTssStopCount(String summary) {
        if (summary == null || summary.isBlank()) {
            return 0;
        }
        int total = 0;
        Matcher m = NUMBER_TOKEN_PATTERN.matcher(summary);
        while (m.find()) {
            try {
                total += Integer.parseInt(m.group());
            } catch (NumberFormatException ignored) {
            }
        }
        return total;
    }

    public static int abortAllStrikes(ServerPlayer operator) {
        ensureHandles();
        if (!ModConfig.ALLOW_ABORT_FOR_NON_OPS.get() && !operator.hasPermissions(2)) {
            return -1;
        }
        if (abortAllStrikesHandle == null && stopAllTssHandle == null) {
            return 0;
        }
        try {
            int stopped = (abortAllStrikesHandle != null) ? (int) abortAllStrikesHandle.invokeExact() : 0;
            String tssSummary = "";
            MinecraftServer server = operator.getServer();
            if (stopAllTssHandle != null && server != null) {
                String res = (String) stopAllTssHandle.invokeExact(server);
                tssSummary = res != null ? res : "";
            }
            int effectiveStopped = Math.max(stopped, parseTssStopCount(tssSummary));
            synchronized (ACTIVE_STRIKES) {
                ACTIVE_STRIKES.clear();
            }
            LOGGER.info("Emergency Abort executed by {}: tssStrikes={}, effective={}, tssSummary='{}'",
                    operator.getGameProfile().getName(), stopped, effectiveStopped, tssSummary);
            return effectiveStopped;
        } catch (Throwable t) {
            LOGGER.error("Failed to abort orbital strikes", t);
            return 0;
        }
    }

    public static List<ActiveStrike> getActiveStrikes(ServerLevel level) {
        String dim = level.dimension().location().toString();
        long now = level.getGameTime();
        List<ActiveStrike> result = new ArrayList<>();
        synchronized (ACTIVE_STRIKES) {
            Iterator<ActiveStrike> it = ACTIVE_STRIKES.iterator();
            while (it.hasNext()) {
                ActiveStrike s = it.next();
                if (s.dimension().equals(dim)) {
                    if (s.remainingTicks(now) <= 0) {
                        it.remove();
                    } else {
                        result.add(s);
                    }
                }
            }
        }
        return result;
    }

    private static final Pattern PROTOCOL_CODE_PATTERN =
            Pattern.compile("\\bSS[-_ ]?0*(\\d{1,2})\\b", Pattern.CASE_INSENSITIVE);

    /**
     * Returns a concise protocol label (e.g. "SS-01" .. "SS-06") for compact desk keys and HUD buttons,
     * avoiding the shared pack tier name ("The Shooting Star") repeating across every button.
     */
    public static String shortProtocolLabel(SkillMetadata sm) {
        if (sm == null) {
            return "SS-01";
        }
        return formatShortProtocolLabel(sm.id(), sm.title(), sm.tier(), sm.index());
    }

    public static String formatShortProtocolLabel(String id, String title, String tier, int index) {
        if (title != null && !title.isEmpty()) {
            Matcher m = PROTOCOL_CODE_PATTERN.matcher(title);
            if (m.find()) {
                int num = Integer.parseInt(m.group(1));
                return String.format(Locale.ROOT, "SS-%02d", num);
            }
        }
        if (id != null && !id.isEmpty()) {
            Matcher m = PROTOCOL_CODE_PATTERN.matcher(id);
            if (m.find()) {
                int num = Integer.parseInt(m.group(1));
                return String.format(Locale.ROOT, "SS-%02d", num);
            }
        }
        if (tier != null && !tier.isEmpty() && !tier.equalsIgnoreCase("The Shooting Star")) {
            Matcher m = PROTOCOL_CODE_PATTERN.matcher(tier);
            if (m.find()) {
                int num = Integer.parseInt(m.group(1));
                return String.format(Locale.ROOT, "SS-%02d", num);
            }
        }
        return String.format(Locale.ROOT, "SS-%02d", Math.max(1, index + 1));
    }

    private static boolean canTrackStrikeActiveFor(Skill skill) {
        if (skill == null) {
            return false;
        }
        if (findActiveStrikeHandle != null && skillEnumClass != null && skillEnumClass.isInstance(skill)) {
            return true;
        }
        String id = skill.id();
        if ("solar_flare".equals(id) && solarFlareFlyingMethod != null) {
            return true;
        }
        if ("metal_star".equals(id) && metalStarActiveMapField != null) {
            return true;
        }
        if (saSpellRunningMethod != null
                && skill.getClass().getName().startsWith("dev.ss05.halley.")
                && !"stellar_convergence".equals(id)) {
            return true;
        }
        return false;
    }

    private static boolean isStrikeActiveFor(Skill skill, UUID playerUuid) {
        if (skill == null || playerUuid == null) {
            return false;
        }
        if (findActiveStrikeHandle != null && skillEnumClass != null && skillEnumClass.isInstance(skill)) {
            try {
                Object active = findActiveStrikeHandle.invoke(skill, playerUuid);
                return active != null;
            } catch (Throwable t) {
                LOGGER.debug("Active strike check fallback", t);
                return false;
            }
        }
        String id = skill.id();
        if ("solar_flare".equals(id) && solarFlareFlyingMethod != null) {
            try {
                return Boolean.TRUE.equals(solarFlareFlyingMethod.invoke(null, playerUuid));
            } catch (Throwable ignored) {
                return false;
            }
        }
        if ("metal_star".equals(id) && metalStarActiveMapField != null) {
            try {
                Object map = metalStarActiveMapField.get(null);
                return map instanceof java.util.Map<?, ?> m && m.containsKey(playerUuid);
            } catch (Throwable ignored) {
                return false;
            }
        }
        if (saSpellRunningMethod != null
                && skill.getClass().getName().startsWith("dev.ss05.halley.")
                && !"stellar_convergence".equals(id)) {
            try {
                return Boolean.TRUE.equals(saSpellRunningMethod.invoke(null, skill, playerUuid));
            } catch (Throwable ignored) {
                return false;
            }
        }
        return false;
    }

    private static void ensureHandles() {
        if (handlesResolved) {
            return;
        }
        synchronized (TssBridge.class) {
            if (handlesResolved) {
                return;
            }
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            try {
                Class<?> handlerClass = Class.forName("cyou.rimuru.shootingstardemo.mc1211.ll1i111l11");
                castSkillHandle = lookup.findStatic(
                        handlerClass,
                        "liiillli1l",
                        MethodType.methodType(
                                void.class,
                                ServerPlayer.class,
                                int.class,
                                float.class,
                                float.class,
                                float.class,
                                float.class,
                                boolean.class,
                                int.class
                        )
                );

                Class<?> managerClass = Class.forName("cyou.rimuru.shootingstardemo.mc1211.i11i1ii111");
                abortAllStrikesHandle = lookup.findStatic(
                        managerClass,
                        "liiillli1l",
                        MethodType.methodType(int.class)
                );

                skillEnumClass = Class.forName("cyou.rimuru.shootingstardemo.mc1211.liii1iii1");
                Class<?> strikeBaseClass = Class.forName("cyou.rimuru.shootingstardemo.mc1211.lii11i1li");
                findActiveStrikeHandle = lookup.findStatic(
                        managerClass,
                        "liiillli1l",
                        MethodType.methodType(strikeBaseClass, skillEnumClass, UUID.class)
                );

                try {
                    playerCooldownArrayHandle = lookup.findStatic(
                            handlerClass,
                            "liiillli1l",
                            MethodType.methodType(long[].class, ServerPlayer.class)
                    );
                } catch (Throwable t) {
                    LOGGER.warn("TSS player cooldown array handle unavailable; falling back to active-strike probe", t);
                }

                for (String sfClass : new String[]{"dev.solarflare.mc1211.Strikes", "dev.solarflare.mc1201.Strikes", "dev.solarflare.Strikes"}) {
                    try {
                        Class<?> sfStrikes = Class.forName(sfClass);
                        java.lang.reflect.Method m = sfStrikes.getDeclaredMethod("flying", UUID.class);
                        m.setAccessible(true);
                        solarFlareFlyingMethod = m;
                        break;
                    } catch (Throwable ignored) {
                    }
                }

                try {
                    Class<?> msMgr = Class.forName("dev.metalstar.StrikeManager");
                    java.lang.reflect.Field f = msMgr.getDeclaredField("ACTIVE");
                    f.setAccessible(true);
                    metalStarActiveMapField = f;
                } catch (Throwable ignored) {
                }

                try {
                    Class<?> saSpell = Class.forName("dev.ss05.halley.compat.v1_6_1.Spell");
                    java.lang.reflect.Method m = saSpell.getDeclaredMethod("running", Skill.class, UUID.class);
                    m.setAccessible(true);
                    saSpellRunningMethod = m;
                } catch (Throwable ignored) {
                }

                try {
                    Class<?> commandClass = Class.forName("cyou.rimuru.shootingstardemo.mc1211.liilli11i1");
                    stopAllTssHandle = lookup.findStatic(
                            commandClass,
                            "liiillli1l",
                            MethodType.methodType(String.class, MinecraftServer.class)
                    );
                } catch (Throwable t) {
                    LOGGER.warn("TSS full-stop command handle unavailable; falling back to server-only abort", t);
                }
            } catch (Throwable t) {
                LOGGER.error("Failed to resolve The Shooting Star bridge handles", t);
            } finally {
                handlesResolved = true;
            }
        }
    }
}
