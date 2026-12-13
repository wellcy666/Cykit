package com.cfh;

import com.cfh.mixin.RenderPipelinesAccessor;
import com.cfh.mixin.RenderTypeInvoker;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 26.1.2 的自建“不测深度”线段 RenderType。
 * 建不起来就返回 null，渲染层退回普通描边（有深度遮挡）。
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
                        .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                        .build();
                RenderPipelinesAccessor.cytool$register(pipeline);
                RenderSetup setup = RenderSetup.builder(pipeline)
                        .bufferSize(1536)
                        .createRenderSetup();
                type = RenderTypeInvoker.cytool$create("cytool_lines_xray", setup);
                CfhMod.log("穿透管线已建立（ALWAYS_PASS）");
            } catch (Throwable t) {
                CfhMod.log("穿透管线建立失败，退回普通描边: " + t);
                type = null;
            }
        }
        return type;
    }
}
