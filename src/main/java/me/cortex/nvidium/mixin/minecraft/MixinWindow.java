package me.cortex.nvidium.mixin.minecraft;

import com.mojang.blaze3d.platform.Window;
import me.cortex.nvidium.Nvidium;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public class MixinWindow {
    // Forge port: the GL context exists once the constructor returns
    @Inject(method = "<init>", at = @At("RETURN"))
    private void init(CallbackInfo ci) {
        Nvidium.checkSystemIsCapable();
    }
}
