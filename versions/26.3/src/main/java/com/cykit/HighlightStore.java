package com.cykit;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** 高亮目标仓库：去重、计时、清理。纯 Java，可脱离游戏自测。 */
public final class HighlightStore {

    private final List<HighlightTarget> targets = new ArrayList<>();
    private int maxTargets = 1024;
    private long defaultDurationMs = 60_000L;

    public void setMaxTargets(int maxTargets) {
        this.maxTargets = Math.max(1, maxTargets);
    }

    public void setDefaultDurationMs(long ms) {
        this.defaultDurationMs = Math.max(1_000L, ms);
    }

    public long defaultDurationMs() {
        return this.defaultDurationMs;
    }

    /** 新一轮 finder 开始时清空旧结果。 */
    public void reset() {
        this.targets.clear();
    }

    public void clear() {
        this.targets.clear();
    }

    public int size() {
        return this.targets.size();
    }

    public List<HighlightTarget> snapshot() {
        return new ArrayList<>(this.targets);
    }

    /**
     * 添加或刷新一条目标。
     *
     * @return true 表示这是一条新目标（用于聊天提示）
     */
    public boolean add(int x, int y, int z, String dimension, String label, String count,
                       FinderParse.Kind kind, boolean entityTarget, long now) {
        String key = dimension + "|" + x + "|" + y + "|" + z + "|" + kind;
        for (int i = 0; i < this.targets.size(); i++) {
            HighlightTarget t = this.targets.get(i);
            if (t.key().equals(key)) {
                // 同坐标再次出现：续期，不重复画框
                HighlightTarget refreshed = new HighlightTarget(t.x, t.y, t.z, t.dimension, label,
                        count == null ? t.count : count, t.kind, t.entityTarget, t.createdAt,
                        now + this.defaultDurationMs);
                this.targets.set(i, refreshed);
                return false;
            }
        }
        if (this.targets.size() >= this.maxTargets) {
            // 满员时淘汰最早过期的（不是最早插入的：刷新过的目标不该被挤掉）
            int oldest = 0;
            for (int i = 1; i < this.targets.size(); i++) {
                if (this.targets.get(i).expireAt < this.targets.get(oldest).expireAt) {
                    oldest = i;
                }
            }
            this.targets.remove(oldest);
        }
        this.targets.add(new HighlightTarget(x, y, z, dimension, label, count, kind, entityTarget,
                now, now + this.defaultDurationMs));
        return true;
    }

    /** 移除过期目标。 */
    public void prune(long now) {
        Iterator<HighlightTarget> it = this.targets.iterator();
        while (it.hasNext()) {
            if (it.next().expired(now)) {
                it.remove();
            }
        }
    }

    /** 按与玩家距离升序返回，供 HUD 与 list 指令使用。 */
    public List<HighlightTarget> sortedByDistance(double px, double py, double pz) {
        List<HighlightTarget> copy = new ArrayList<>(this.targets);
        copy.sort((a, b) -> Double.compare(distSq(a, px, py, pz), distSq(b, px, py, pz)));
        return copy;
    }

    private static double distSq(HighlightTarget t, double px, double py, double pz) {
        double dx = (t.x + 0.5) - px;
        double dy = (t.y + 0.5) - py;
        double dz = (t.z + 0.5) - pz;
        return dx * dx + dy * dy + dz * dz;
    }
}
