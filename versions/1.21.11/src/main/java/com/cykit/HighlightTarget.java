package com.cykit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 一条 finder 结果对应的可高亮目标。
 * 纯数据类，不依赖 Minecraft 类，方便脱离游戏做单元自测。
 */
public final class HighlightTarget {

    public final int x;
    public final int y;
    public final int z;
    /** 维度 id，例如 minecraft:overworld */
    public final String dimension;
    /** 展示用名称（容器/实体/方块） */
    public final String label;
    /** 数量文本，可能为 null */
    public final String count;
    /** 命中类别 */
    public final FinderParse.Kind kind;
    public final long createdAt;
    public final long expireAt;
    /** 这条结果是不是“实体容器”（矿车/展示框/掉落物）：是的话只画实体，永不退回方块框 */
    public final boolean entityTarget;

    public HighlightTarget(int x, int y, int z, String dimension, String label,
                           String count, FinderParse.Kind kind, boolean entityTarget,
                           long createdAt, long expireAt) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension == null ? "minecraft:overworld" : dimension;
        this.label = label == null || label.isEmpty() ? "?" : label;
        this.count = count;
        this.kind = kind == null ? FinderParse.Kind.UNKNOWN : kind;
        this.createdAt = createdAt;
        this.expireAt = expireAt;
        this.entityTarget = entityTarget;
    }

    public boolean expired(long now) {
        return now > this.expireAt;
    }

    public String label() {
        return this.label;
    }

    public String count() {
        return this.count;
    }

    public String dimension() {
        return this.dimension;
    }

    /** 到方块中心的距离平方。 */
    public double distanceToSqr(double px, double py, double pz) {
        double dx = (this.x + 0.5) - px;
        double dy = (this.y + 0.5) - py;
        double dz = (this.z + 0.5) - pz;
        return dx * dx + dy * dy + dz * dz;
    }

    /** 同一维度 + 同一坐标 + 同一类别视为同一条，重复输出只刷新时间。 */
    public String key() {
        return this.dimension + "|" + this.x + "|" + this.y + "|" + this.z + "|" + this.kind;
    }

    /** 由内容派生的稳定颜色（RGB），保证同名容器颜色一致。 */
    public int rgb() {
        String seed = this.label.toLowerCase(Locale.ROOT);
        int h = 0x811c9dc5;
        for (int i = 0; i < seed.length(); i++) {
            h ^= seed.charAt(i);
            h *= 0x01000193;
        }
        float hue = ((h >>> 8) & 0xFFFF) / 65535.0f;
        // 固定饱和度/亮度，保证在暗处与亮处都可见（手工 HSB->RGB，避免引入 AWT）
        return hsb(hue, 0.58f, 1.0f);
    }

    public static List<HighlightTarget> emptyList() {
        return new ArrayList<>();
    }

    private static int hsb(float hue, float sat, float bri) {
        float h6 = (hue - (float) Math.floor(hue)) * 6.0f;
        int i = (int) h6;
        float f = h6 - i;
        float p = bri * (1.0f - sat);
        float q = bri * (1.0f - sat * f);
        float t = bri * (1.0f - sat * (1.0f - f));
        float r;
        float g;
        float b;
        switch (i % 6) {
            case 0 -> { r = bri; g = t; b = p; }
            case 1 -> { r = q; g = bri; b = p; }
            case 2 -> { r = p; g = bri; b = t; }
            case 3 -> { r = p; g = q; b = bri; }
            case 4 -> { r = t; g = p; b = bri; }
            default -> { r = bri; g = p; b = q; }
        }
        int ri = Math.round(Math.min(1f, r) * 255f);
        int gi = Math.round(Math.min(1f, g) * 255f);
        int bi = Math.round(Math.min(1f, b) * 255f);
        return (ri << 16) | (gi << 8) | bi;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "[%d, %d, %d] %s%s @%s", x, y, z, label,
                count == null ? "" : (" x" + count), dimension);
    }
}
