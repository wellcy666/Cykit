package com.cykit;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * 世界级跟踪：只画世界坐标里的方块框。
 * 世界坐标渲染天然跟着视角/移动同步，不存在屏幕投影那套的抖动与“双框”。
 *
 * <p>26.3 起 Fabric 提供了 {@link LevelRenderEvents#BEFORE_GIZMOS} 事件，
 * 用 26.3 的 gizmos 系统（{@link Gizmos#cuboid}）直接画 AABB 线框，
 * 替代旧版的 ShapeRenderer.renderLineBox / renderShape。
 */
public final class CykitRenderer {

    private static final int MAX_DRAWN = 32;
    private static final int MAX_ENTITIES = 4;

    private CykitRenderer() {
    }

    public static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(CykitRenderer::onBeforeGizmos);
    }

    private static void onBeforeGizmos(LevelRenderContext ctx) {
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

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        List<HighlightTarget> nearest = new ArrayList<>(targets);
        nearest.sort((a, b) -> Double.compare(distSq(a, px, py, pz), distSq(b, px, py, pz)));

        float width = (float) CykitValues.outlineWidth();
        int drawn = 0;
        for (HighlightTarget t : nearest) {
            if (drawn++ >= MAX_DRAWN) {
                break;
            }
            int rgb = colorOf(t, now, drawn);
            int color = (CykitValues.outlineOpacity() << 24) | (rgb & 0xFFFFFF);

            if (t.entityTarget) {
                // 实体目标：只画实体本身；实体走了就什么都不画，绝不退回方块框
                if (CykitValues.entities()) {
                    for (Entity e : containerEntities(level, t, 2.0)) {
                        AABB bb = e.getBoundingBox().inflate(0.03);
                        Gizmos.cuboid(bb, GizmoStyle.stroke(color, width));
                    }
                }
            } else {
                AABB box = new AABB(t.x, t.y, t.z, t.x + 1.0, t.y + 1.0, t.z + 1.0).inflate(0.004);
                Gizmos.cuboid(box, GizmoStyle.stroke(color, width));
            }
        }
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
