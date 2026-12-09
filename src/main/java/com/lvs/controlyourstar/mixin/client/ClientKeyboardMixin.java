package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.ClientInit;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class ClientKeyboardMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void cys$onKeyPress(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        ClientInit.onKeyPress(key, action);
    }
}
