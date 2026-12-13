package com.cfh;

import com.cfh.mixin.RenderPipelinesAccessor;
import com.cfh.mixin.RenderTypeInvoker;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 1.21.11 的自建“不测深度”线段 RenderType。
 * 建不起来就返回 null，渲染层退回 RenderTypes.lines()（有深度遮挡）。
 */
public final class CfhXrayType {

    private static RenderType type;
    private static boolean built = false;

    private CfhXrayType() {
    }

    public static RenderType get() {
        if (!built) {
            built = true;
            try {
                RenderPipeline pipeline = RenderPipeline
                        .builder(RenderPipelinesAccessor.cytool$linesSnippet())
                        .withLocation("pipeline/cytool_lines_xray")
                        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .build();
                RenderPipelinesAccessor.cytool$register(pipeline);
                RenderSetup setup = RenderSetup.builder(pipeline)
                        .bufferSize(1536)
                        .createRenderSetup();
                type = RenderTypeInvoker.cytool$create("cytool_lines_xray", setup);
                CfhMod.log("穿透管线已建立（NO_DEPTH_TEST）");
            } catch (Throwable t) {
                CfhMod.log("穿透管线建立失败，退回普通描边: " + t);
                type = null;
            }
        }
        return type;
    }
}
