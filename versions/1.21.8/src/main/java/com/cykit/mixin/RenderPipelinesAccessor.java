package com.cykit.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 1.21.8 里 LINES_SNIPPET 与 register 都是私有的，用 accessor 拿来做一条“不测深度”的线段管线。 */
@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {

    @Accessor("LINES_SNIPPET")
    static RenderPipeline.Snippet cytool$linesSnippet() {
        throw new AssertionError();
    }

    @Invoker("register")
    static RenderPipeline cytool$register(RenderPipeline pipeline) {
        throw new AssertionError();
    }
}
