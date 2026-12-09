package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.client.render.WhiteSpaceHubPanels;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiRenderer.class)
public abstract class ClientGuiRendererMixin {
    @ModifyVariable(method = "executeDrawRange", at = @At("HEAD"), argsOnly = true)
    private RenderTarget cys$redirectOffscreenTarget(RenderTarget original) {
        RenderTarget override = WhiteSpaceHubPanels.getActiveOffscreenTarget();
        return override != null ? override : original;
    }
}
