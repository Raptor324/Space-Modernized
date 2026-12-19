package com.space_m.dim.tekto;

import dev.architectury.registry.client.rendering.RenderTypeRegistry;
import net.minecraft.client.renderer.RenderType;

/** Client: Tetrachlorkohlenstoff (CCL) durchscheinend wie {@code BlockFluidBase.getRenderBlockPass() == 1}. */
public final class TektoClient {

    private TektoClient() {}

    public static void setup() {
        RenderTypeRegistry.register(RenderType.translucent(), TektoBlocks.CCL_FLUID.get(), TektoBlocks.CCL_FLOWING.get());
    }
}
