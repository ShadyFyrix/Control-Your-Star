package com.lvs.controlyourstar.mixin;

import com.lvs.controlyourstar.bridge.RemoteCastContext;
import cyou.rimuru.rimulib.mc1201.skill.SkillSet;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "cyou.rimuru.shootingstardemo.mc1201.li1i11ll1", remap = false)
public final class RemoteHoldMixin {
    @Inject(
            method = "liiillli1l(Lnet/minecraft/world/entity/player/Player;Lcyou/rimuru/rimulib/mc1201/skill/SkillSet;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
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
