package com.cykit;

import com.cykit.mixin.RenderPipelinesAccessor;
import com.cykit.mixin.RenderTypeInvoker;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 26.1.2 的普通线段 RenderType（替代被移除的 RenderType.lines()）。
 * 保留默认深度测试（有遮挡），是穿透管线建不起来时的兜底。
 */
public final class CykitLinesType {

    private static RenderType type;
    private static boolean built = false;

    private CykitLinesType() {
    }

    public static RenderType get() {
        if (!built) {
            built = true;
            try {
                RenderPipeline pipeline = RenderPipeline
                        .builder(RenderPipelinesAccessor.cytool$linesSnippet())
                        .withLocation("pipeline/cytool_lines")
                        .build();
                RenderPipelinesAccessor.cytool$register(pipeline);
                RenderSetup setup = RenderSetup.builder(pipeline)
                        .bufferSize(1536)
                        .createRenderSetup();
                type = RenderTypeInvoker.cytool$create("cytool_lines", setup);
                CykitMod.log("普通线段管线已建立");
            } catch (Throwable t) {
                CykitMod.log("普通线段管线建立失败: " + t);
                type = null;
            }
        }
        return type;
    }
}
