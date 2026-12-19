package com.space_m.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.space_m.client.sky.SkyIrisComposite;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
public class IrisSkyCompositeMixin {

    @Inject(method = "beginTranslucents", at = @At("TAIL"), require = 0)
    private void space_m$compositeSkyFbo(CallbackInfo ci) {
        SkyIrisComposite.compositeIfReady(this);
    }
}
