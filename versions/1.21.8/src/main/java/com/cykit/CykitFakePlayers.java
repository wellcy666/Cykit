package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import top.hendrixshen.magiclib.api.malilib.config.MagicConfigManager;

import java.util.List;

/**
 * 假人（Carpet /player 命令封装）。
 *
 * <p>纯客户端 mod 无法在服务器生成真实实体，这里把 Carpet（或 Carpet Org Addition）
 * 的 {@code /player <名> spawn / kill} 命令封装成热键：
 *
 * <ul>
 *   <li>召唤热键：按一次发 {@code /player <前缀>N spawn}（Carpet 默认在命令发送者脚下生成），
 *       尾数 N 依次叠加（botCounter 配置可手动改）；编号若已被占用自动跳到下一个空闲号；
 *       <b>准星指向假人时 350ms 内连按两次召唤键 = 让该假人下线</b>；</li>
 *   <li>下线热键：准星指向假人时按下，发 {@code /player <名> kill}；</li>
 *   <li>重置尾数热键：计数器回到 1。</li>
 * </ul>
 *
 * <p>尾数从当前在线假人和计数器共同推断：新编号取「在线最大尾数 + 1」与「计数器」的较大者，
 * 避免重置计数器后重复召唤同名假人被 Carpet 拒绝。
 */
public final class CykitFakePlayers {

    /** 双击召唤键视为「下线」的判定窗口。 */
    private static final long DOUBLE_PRESS_MS = 350;

    private static long lastSpawnPress = 0;

    private CykitFakePlayers() {
    }

    public static void register() {
        MagicConfigManager.setHotkeyCallback(CykitOptions.spawnBot, CykitFakePlayers::onSpawnPress, true);
        MagicConfigManager.setHotkeyCallback(CykitOptions.killBot, CykitFakePlayers::killAimed, true);
        MagicConfigManager.setHotkeyCallback(CykitOptions.resetBotCounter, () -> CykitValues.setBotTailStart(1), true);
    }

    private static void onSpawnPress() {
        Minecraft mc = Minecraft.getInstance();
        Player self = mc.player;
        if (self == null || mc.level == null) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean doublePress = now - lastSpawnPress <= DOUBLE_PRESS_MS;
        lastSpawnPress = now;

        Entity aimed = aimedBot(mc);

        // 双击下线方案开启时：准星指假人的单击不召唤——第二击才下线
        // （防误触：召唤键与下线键共用时，kill 后也不会再冒出新假人）；
        // 关闭时指假人单击照常召唤，下线只能用专用热键
        if (CykitValues.doublePressKill() && aimed != null) {
            if (doublePress) {
                sendKill(mc, botName(aimed));
            }
            return;
        }
        spawnNext(mc);
    }

    /** 召唤假人：编号从「尾数起始点」开始，被占用才顺延（/player <名> spawn，Carpet 在发送者脚下生成）。 */
    private static void spawnNext(Minecraft mc) {
        if (mc.player == null || mc.player.connection == null || mc.level == null) {
            return;
        }
        String prefix = CykitValues.botPrefix();
        int n = CykitValues.botTailStart();
        while (isOnline(mc, prefix + n)) {
            n++;
        }
        String name = prefix + n;
        mc.player.connection.sendCommand("player " + name + " spawn");
        CykitValues.setBotTailStart(n + 1);
        feedback(mc, "§a[CY] 已召唤假人 §f" + name);
    }

    /** 准星指向假人时按下线热键：/player <名> kill。 */
    private static void killAimed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Entity aimed = aimedBot(mc);
        if (aimed == null) {
            feedback(mc, "§7[CY] 准星未指向假人（前缀 " + CykitValues.botPrefix() + "，判定距离 " + (int) CykitValues.killRange() + " 格）");
            return;
        }
        sendKill(mc, botName(aimed));
    }

    private static void sendKill(Minecraft mc, String name) {
        if (mc.player == null || mc.player.connection == null) {
            return;
        }
        mc.player.connection.sendCommand("player " + name + " kill");
        feedback(mc, "§a[CY] 已让假人下线 §f" + name);
    }

    /**
     * 准星指向的假人：从相机位置沿视线方向发射线，命中前缀匹配的在线假人
     * （AABB.clip），距离上限由 killRange 配置。多个命中取最近。
     */
    private static Entity aimedBot(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return null;
        }
        Vec3 start = mc.player.getEyePosition();
        Vec3 end = start.add(mc.player.getViewVector(1.0f).scale(CykitValues.killRange()));
        String prefix = CykitValues.botPrefix();

        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Player p : mc.level.players()) {
            if (p == mc.player || !p.getGameProfile().getName().startsWith(prefix)) {
                continue;
            }
            var hit = p.getBoundingBox().inflate(0.1).clip(start, end);
            if (hit.isPresent()) {
                double d = hit.get().distanceToSqr(start);
                if (d < bestDist) {
                    bestDist = d;
                    best = p;
                }
            }
        }
        return best;
    }

    private static String botName(Entity e) {
        // 假人一定是 RemotePlayer（其他玩家），直接取档案名，避开计分板改名干扰
        return e instanceof RemotePlayer rp ? rp.getGameProfile().getName() : e.getName().getString();
    }

    private static boolean isOnline(Minecraft mc, String name) {
        return mc.level.players().stream().anyMatch(p -> p.getGameProfile().getName().equals(name));
    }


    private static void feedback(Minecraft mc, String msg) {
        mc.player.displayClientMessage(Component.literal(msg), false);
    }
}
