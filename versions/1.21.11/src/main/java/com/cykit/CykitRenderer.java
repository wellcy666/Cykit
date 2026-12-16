package com.cykit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.21.11 渲染层：
 *  - ShapeRenderer.renderLineBox 已被删，这里自己往 VertexConsumer 里写 12 条边；
 *  - 线段顶点格式多一个 LineWidth 元素，不写会崩；
 *  - 事件面板是 WorldRenderEvents.END_MAIN，RenderType 在 rendertype 包。
 */
public final class CykitRenderer {

    private static final int MAX_DRAWN = 32;
    private static final int MAX_ENTITIES = 4;

    private CykitRenderer() {
    }

    public static void register() {
        WorldRenderEvents.END_MAIN.register(CykitRenderer::render);
    }

    private static void render(WorldRenderContext ctx) {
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
        PoseStack pose = ctx.matrices();
        MultiBufferSource consumers = ctx.consumers();
        if (pose == null || consumers == null) {
            return;
        }

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        List<HighlightTarget> nearest = new ArrayList<>(targets);
        nearest.sort((a, b) -> Double.compare(distSq(a, px, py, pz), distSq(b, px, py, pz)));

        RenderType type = CykitValues.through() ? CykitXrayType.get() : null;
        if (type == null) {
            type = RenderTypes.lines();
        }
        VertexConsumer lines = consumers.getBuffer(type);

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();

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
                // 实体目标：只画实体，实体走了就不画（不会退回方块框）
                if (CykitValues.entities()) {
                    for (Entity e : containerEntities(level, t, 2.0)) {
                        drawBox(lines, mat, e.getBoundingBox().inflate(0.03), r, g, b, alpha);
                    }
                }
            } else {
                drawBox(lines, mat, new AABB(t.x, t.y, t.z, t.x + 1.0, t.y + 1.0, t.z + 1.0).inflate(0.004),
                        r, g, b, alpha);
            }
        }
        pose.popPose();
    }

    static void drawBox(VertexConsumer vc, Matrix4f mat, AABB b,
                        float r, float g, float bl, float a) {
        float x1 = (float) b.minX;
        float y1 = (float) b.minY;
        float z1 = (float) b.minZ;
        float x2 = (float) b.maxX;
        float y2 = (float) b.maxY;
        float z2 = (float) b.maxZ;

        edge(vc, mat, x1, y1, z1, x2, y1, z1, r, g, bl, a);
        edge(vc, mat, x2, y1, z1, x2, y1, z2, r, g, bl, a);
        edge(vc, mat, x2, y1, z2, x1, y1, z2, r, g, bl, a);
        edge(vc, mat, x1, y1, z2, x1, y1, z1, r, g, bl, a);

        edge(vc, mat, x1, y2, z1, x2, y2, z1, r, g, bl, a);
        edge(vc, mat, x2, y2, z1, x2, y2, z2, r, g, bl, a);
        edge(vc, mat, x2, y2, z2, x1, y2, z2, r, g, bl, a);
        edge(vc, mat, x1, y2, z2, x1, y2, z1, r, g, bl, a);

        edge(vc, mat, x1, y1, z1, x1, y2, z1, r, g, bl, a);
        edge(vc, mat, x2, y1, z1, x2, y2, z1, r, g, bl, a);
        edge(vc, mat, x2, y1, z2, x2, y2, z2, r, g, bl, a);
        edge(vc, mat, x1, y1, z2, x1, y2, z2, r, g, bl, a);
    }

    /** 1.21.11 的线段顶点必须带 LineWidth。 */
    private static void edge(VertexConsumer vc, Matrix4f mat,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float r, float g, float b, float a) {
        float width = (float) CykitValues.outlineWidth();
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setNormal(0.0f, 1.0f, 0.0f).setLineWidth(width);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setNormal(0.0f, 1.0f, 0.0f).setLineWidth(width);
    }

    /** 该格里（或紧贴该格）的容器类实体；玩家与普通生物不算。 */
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
