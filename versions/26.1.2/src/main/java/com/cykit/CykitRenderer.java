package com.cykit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.ArrayList;
import java.util.List;

/**
 * 世界级跟踪：只画世界坐标里的方块框。
 * 世界坐标渲染天然跟着视角/移动同步，不存在屏幕投影那套的抖动与“双框”。
 *
 * <p>1.21.9 起 Fabric 移除了 WorldRenderEvents，改由 LevelRendererMixin 在
 * renderBlockOutline 尾部调用 {@link #renderLevel}，直接用 PoseStack + BufferSource 画线框。
 */
public final class CykitRenderer {

    private static final int MAX_DRAWN = 32;
    private static final int MAX_ENTITIES = 4;

    private CykitRenderer() {
    }

    /**
     * 由 LevelRendererMixin 在方块轮廓画完后调用。
     *
     * @param pose    干净的 PoseStack（不含相机平移，调用方需自行 translate）
     * @param buffers 当前帧的 BufferSource
     * @param cam     相机世界坐标
     */
    public static void renderLevel(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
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
        if (pose == null || buffers == null || cam == null) {
            return;
        }

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        List<HighlightTarget> nearest = new ArrayList<>(targets);
        nearest.sort((a, b) -> Double.compare(distSq(a, px, py, pz), distSq(b, px, py, pz)));

        // 穿透：用自建的不测深度线段管线（世界坐标，稳定不抖）；建不起来就退回普通描边
        RenderType type = CykitValues.through() ? CykitXrayType.get() : null;
        if (type == null) {
            type = CykitLinesType.get();
        }
        VertexConsumer lines = buffers.getBuffer(type);

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);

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
                        AABB bb = e.getBoundingBox().inflate(0.03);
                        drawBox(pose, lines, bb, r, g, b);
                    }
                }
            } else {
                AABB box = new AABB(t.x, t.y, t.z, t.x + 1.0, t.y + 1.0, t.z + 1.0).inflate(0.004);
                drawBox(pose, lines, box, r, g, b);
            }
        }
        pose.popPose();
        buffers.endBatch(type);
    }

    /**
     * 画一个 AABB 的线框。26.1.2 移除了 ShapeRenderer.renderLineBox，
     * 改用 ShapeRenderer.renderShape + Shapes.create(AABB)（内部 forAllEdges 画 12 条边）。
     */
    private static void drawBox(PoseStack pose, VertexConsumer lines, AABB box, float r, float g, float b) {
        // ARGB.colorFromFloat 参数顺序是 (alpha, r, g, b)，此前误传成 (r, g, b, 1.0f)，
        // alpha 吃到的是红色通道：默认色勉强可见，改成红通道低的颜色就整条线隐形
        float a = CykitValues.outlineOpacity() / 255.0f;
        int color = ARGB.colorFromFloat(a, r, g, b);
        ShapeRenderer.renderShape(pose, lines, Shapes.create(box), 0.0, 0.0, 0.0, color,
                (float) CykitValues.outlineWidth());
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
