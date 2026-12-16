package com.cykit;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 世界级跟踪：只画世界坐标里的方块框。
 * 世界坐标渲染天然跟着视角/移动同步，不存在屏幕投影那套的抖动与“双框”。
 */
public final class CykitRenderer {

    private static final int MAX_DRAWN = 32;
    private static final int MAX_ENTITIES = 4;

    private CykitRenderer() {
    }

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(CykitRenderer::render);
    }

    private static void render(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || ctx.camera() == null) {
            return;
        }
        if (!CykitValues.enabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        CykitMod.STORE.prune(now);
        List<HighlightTarget> targets = CykitMod.visibleTargets();
        if (targets.isEmpty()) {
            return;
        }
        PoseStack pose = ctx.matrixStack();
        if (pose == null) {
            return;
        }

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        List<HighlightTarget> nearest = new ArrayList<>(targets);
        nearest.sort((a, b) -> Double.compare(distSq(a, px, py, pz), distSq(b, px, py, pz)));

        Vec3 cam = ctx.camera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        // 穿透：用自建的不测深度线段管线（世界坐标，稳定不抖）；建不起来就退回普通描边
        RenderType type = CykitValues.through() ? CykitXrayType.get() : null;
        if (type == null) {
            type = RenderType.lines();
        }
        VertexConsumer lines = buffers.getBuffer(type);

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        // 线宽：1.21.8 的 LINES 管线有 LineWidth uniform，自建穿透管线同样继承
        RenderSystem.lineWidth((float) CykitValues.outlineWidth());

        float alpha = CykitValues.outlineOpacity() / 255.0f;
        int drawn = 0;
        for (HighlightTarget t : nearest) {
            if (drawn++ >= MAX_DRAWN) {
                break;
            }
            int rgb = colorOf(t, now, drawn);
            float r = ((rgb >> 16) & 0xFF) / 255.0f;
            float g = ((rgb >> 8) & 0xFF) / 255.0f;
            float b = (rgb & 0xFF) / 255.0f;

            if (t.entityTarget) {
                // 实体目标：只画实体本身；实体走了就什么都不画，绝不退回方块框
                if (CykitValues.entities()) {
                    for (Entity e : containerEntities(level, t, 2.0)) {
                        ShapeRenderer.renderLineBox(pose, lines, e.getBoundingBox().inflate(0.03),
                                r, g, b, alpha);
                    }
                }
            } else {
                AABB box = new AABB(t.x, t.y, t.z, t.x + 1.0, t.y + 1.0, t.z + 1.0).inflate(0.004);
                ShapeRenderer.renderLineBox(pose, lines, box, r, g, b, alpha);
            }
        }
        pose.popPose();
        RenderSystem.lineWidth(1.0f);
        buffers.endBatch(type);
    }

    /** 取该格里（或紧贴该格）的容器类实体，玩家与普通生物一律不算。 */
    private static List<Entity> containerEntities(ClientLevel level, HighlightTarget t, double radius) {
        BlockPos pos = new BlockPos(t.x, t.y, t.z);
        AABB scan = new AABB(pos).inflate(radius);
        List<Entity> found = level.getEntities((Entity) null, scan,
                e -> !(e instanceof Player) && !e.isSpectator() && !e.isRemoved());
        List<Entity> out = new java.util.ArrayList<>();
        for (Entity e : found) {
            if (out.size() >= MAX_ENTITIES) {
                break;
            }
            boolean sameBlock = e.blockPosition().equals(pos);
            boolean containerLike = e instanceof ItemFrame
                    || e instanceof ItemEntity
                    || e instanceof ContainerEntity;
            if (sameBlock || containerLike) {
                out.add(e);
            }
        }
        return out;
    }

    /** 固定颜色优先，否则按容器名散列。 */
    static int colorOf(HighlightTarget t, long now, int index) {
        int fixed = CykitValues.color();
        return fixed >= 0 ? fixed : t.rgb();
    }

    static double distSq(HighlightTarget t, double px, double py, double pz) {
        double dx = (t.x + 0.5) - px;
        double dy = (t.y + 0.5) - py;
        double dz = (t.z + 0.5) - pz;
        return dx * dx + dy * dy + dz * dz;
    }
}
