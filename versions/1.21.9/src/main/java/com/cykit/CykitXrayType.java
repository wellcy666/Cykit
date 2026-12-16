package com.cykit;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.cykit.mixin.RenderPipelinesAccessor;
import com.cykit.mixin.RenderTypeInvoker;
import net.minecraft.client.renderer.RenderType;

/**
 * 自建“不测深度”的线段 RenderType —— 世界坐标绘制，天然跟着视角，不抖。
 * 建不起来（管线没注册/着色器缺失）就返回 null，调用方退回普通描边。
 */
public final class CykitXrayType {

    private static RenderType type;
    private static boolean built = false;

    private CykitXrayType() {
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
                type = RenderTypeInvoker.cytool$create("cytool_lines_xray", 1536, pipeline,
                        RenderType.CompositeState.builder().createCompositeState(false));
                CykitMod.log("穿透管线已建立（NO_DEPTH_TEST）");
            } catch (Throwable t) {
                CykitMod.log("穿透管线建立失败，退回普通描边: " + t);
                type = null;
            }
        }
        return type;
    }
}
