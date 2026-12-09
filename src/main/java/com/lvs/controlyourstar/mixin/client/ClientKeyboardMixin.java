package com.lvs.controlyourstar.mixin.client;

import com.lvs.controlyourstar.ClientInit;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class ClientKeyboardMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void cys$onKeyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (event != null) {
            ClientInit.onKeyPress(event.key(), action);
        }
    }
}
