package com.lvs.controlyourstar.client;

import com.lvs.controlyourstar.bridge.TssSounds;
import cyou.rimuru.rimulib.mc1211.client.api.SoundApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side audio router powered by Rimulib 1.3.4 {@link SoundApi} ({@code SoundChannel.UI}
 * and {@code SoundChannel.EFFECTS}), ensuring all Orbital Command Console UI chimes, physical
 * switches, dock mechanics, walk-up footsteps, and orbital launch sound effects integrate
 * natively with Rimulib's audio mixer sliders.
 */
public final class ClientTssAudio {
    private static final RandomSource AUDIO_RANDOM = RandomSource.create();

    private ClientTssAudio() {
    }

    public static boolean isUiChannelSound(@Nullable SoundEvent sound) {
        if (sound == null) {
            return true;
        }
        ResourceLocation id = sound.getLocation();
        if (id == null) {
            return true;
        }
        return TssSounds.ID_UI_CLICK.equals(id)
                || TssSounds.ID_DIAL_TICK.equals(id)
                || TssSounds.ID_CONFIRM.equals(id)
                || TssSounds.ID_ERROR.equals(id)
                || TssSounds.ID_TABLE_ENTER.equals(id)
                || TssSounds.ID_TABLE_EXIT.equals(id)
                || TssSounds.ID_SCAN_LOCK.equals(id);
    }

    public static void playUi(@Nullable SoundEvent sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || sound == null) {
            return;
        }
        mc.getSoundManager().play(SoundApi.ui(SimpleSoundInstance.forUI(sound, pitch, volume)));
    }

    public static void playEffectAt(double x, double y, double z, @Nullable SoundEvent sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || sound == null) {
            return;
        }
        SimpleSoundInstance instance = new SimpleSoundInstance(
                sound,
                SoundSource.BLOCKS,
                volume,
                pitch,
                AUDIO_RANDOM,
                x,
                y,
                z
        );
        mc.getSoundManager().play(SoundApi.effects(instance));
    }

    public static void playEffectAt(@Nullable BlockPos pos, @Nullable SoundEvent sound, float volume, float pitch) {
        if (pos == null) {
            playUi(sound, volume, pitch);
            return;
        }
        playEffectAt(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, sound, volume, pitch);
    }

    public static void playDeskSmart(@Nullable BlockPos pos, @Nullable SoundEvent sound, float volume, float pitch) {
        if (sound == null) {
            return;
        }
        if (isUiChannelSound(sound) || pos == null) {
            playUi(sound, volume, pitch);
        } else {
            playEffectAt(pos, sound, volume, pitch);
        }
    }

    public static void playFootstep(@Nullable Vec3 pos, @Nullable SoundEvent sound, float volume, float pitch) {
        if (pos == null || sound == null) {
            return;
        }
        playEffectAt(pos.x, pos.y, pos.z, sound, volume, pitch);
    }
}
