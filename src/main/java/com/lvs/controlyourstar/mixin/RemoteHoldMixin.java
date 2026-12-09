package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.bridge.RemoteCastContext;
import cyou.rimuru.rimulib.skill.SkillSet;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "cyou.rimuru.shootingstardemo.ll1i111l11", remap = false)
public final class RemoteHoldMixin {
    @Inject(
            method = "liiillli1l(Lnet/minecraft/world/entity/player/Player;Lcyou/rimuru/rimulib/skill/SkillSet;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void controlYourStar$allowConsoleCast(
            Player player,
            SkillSet skillSet,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (RemoteCastContext.isActive()) {
            cir.setReturnValue(true);
        }
    }
}
