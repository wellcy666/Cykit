package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.multiplayer.PlayerInfo;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import top.hendrixshen.magiclib.api.malilib.config.MagicConfigManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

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
 *   <li>聊天命令 {@code /bp <范围|all> <player 动作...>}：对范围内在线假人逐个发送 {@code /player <名> <动作>}，动作与 Carpet {@code /player} 一致（含 TIS 的 after/perTick/randomly）并带 Tab 补全（如 /bp 10 attack continuous、/bp 10 use interval 5、/bp 10 dropStack all、/bp 10 sneak、/bp all stop）；</li>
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
        registerBpCommand();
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

        // 短时间内第二次按下召唤键：一律忽略，防止连点/手抖一下召唤出两个假人；
        // 双击下线方案开启且准星指向假人时，第二击改为让该假人下线
        if (doublePress) {
            if (CykitValues.doublePressKill() && aimed != null) {
                sendKill(mc, botName(aimed));
            }
            return;
        }
        // 双击下线方案开启且准星指假人：单击不召唤，等第二击下线
        if (CykitValues.doublePressKill() && aimed != null) {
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

    /** 延迟 0ms 的在线玩家视为假人（Carpet 假人没有真实连接，ping 为 0）。 */
    private static boolean isZeroPingBot(Minecraft mc, Player p) {
        PlayerInfo info = mc.player.connection.getPlayerInfo(p.getUUID());
        return info != null && info.getLatency() == 0;
    }


    /** 注册客户端聊天命令 /bp（Fabric 客户端命令，不会发给服务器解析）。 */
    private static void registerBpCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(LiteralArgumentBuilder.<FabricClientCommandSource>literal("bp")
                        .then(RequiredArgumentBuilder.<FabricClientCommandSource, String>argument(
                                        "range", StringArgumentType.word())
                                .then(RequiredArgumentBuilder.<FabricClientCommandSource, String>argument(
                                                "action", StringArgumentType.greedyString())
                                        .suggests(BP_SUGGESTIONS)
                                        .executes(ctx -> runBp(
                                                StringArgumentType.getString(ctx, "range"),
                                                StringArgumentType.getString(ctx, "action")))))));
    }

    /**
     * /bp &lt;范围|all&gt; &lt;假人命令...&gt;
     * 把范围内（玩家到假人的直线距离，单位格）延迟为 0ms 的在线假人
     * （Carpet 假人没有真实连接，ping 为 0）逐个发送 {@code /player <名> <命令>}；
     * 范围写 all 表示当前世界里所有在线假人。
     */
    private static int runBp(String rangeArg, String action) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null || mc.level == null) {
            return 0;
        }
        String args = action == null ? "" : action.trim();
        while (args.startsWith("/")) {
            args = args.substring(1).trim();
        }
        if (args.isEmpty()) {
            bpUsage(mc);
            return 0;
        }
        String r = rangeArg == null ? "" : rangeArg.trim().toLowerCase(Locale.ROOT);
        boolean all = r.equals("all") || r.equals("*");
        double range = 0;
        if (!all) {
            try {
                range = Double.parseDouble(r);
            } catch (NumberFormatException e) {
                bpUsage(mc);
                return 0;
            }
            if (range < 0) {
                bpUsage(mc);
                return 0;
            }
        }
        Player self = mc.player;
        List<String> names = new ArrayList<>();
        for (Player p : mc.level.players()) {
            if (p == self || !isZeroPingBot(mc, p)) {
                continue;
            }
            String n = profileName(p);
            if (!all) {
                double dx = p.getX() - self.getX();
                double dy = p.getY() - self.getY();
                double dz = p.getZ() - self.getZ();
                if (dx * dx + dy * dy + dz * dz > range * range) {
                    continue;
                }
            }
            names.add(n);
        }
        if (names.isEmpty()) {
            feedback(mc, all
                    ? "§7[CY] 没有在线假人（延迟 0ms）"
                    : "§7[CY] " + (int) Math.ceil(range) + " 格内没有在线假人（延迟 0ms）");
            return 0;
        }
        for (String n : names) {
            mc.player.connection.sendCommand("player " + n + " " + args);
        }
        feedback(mc, "§a[CY] /bp " + r + " " + args + " §a→ §f" + names.size() + " 个假人：" + String.join(", ", names));
        return names.size();
    }

    /** /bp 的 Tab 补全候选：只含对在线假人有意义的 /player 动作（Carpet 本体 + TIS Addition 的 after/perTick/randomly）。 */
    private static final List<String> BP_ACTIONS = List.of(
            "attack", "use", "jump", "swapHands",
            "drop", "dropStack", "hotbar",
            "stop", "kill", "mount", "dismount",
            "sneak", "unsneak", "sprint", "unsprint",
            "look", "turn", "move");

    /** Carpet 动作包参数：once / continuous / interval <gt>，以及 TIS 追加的 after <gt> / perTick <n> / randomly。 */
    private static final List<String> BP_MODES = List.of(
            "once", "continuous", "interval", "after", "perTick", "randomly");
    private static final List<String> BP_NUMERIC_MODES = List.of("interval", "after", "perTick");
    private static final List<String> BP_GAPS = List.of("1", "5", "10", "20");
    private static final List<String> BP_LOOK = List.of("north", "south", "east", "west", "up", "down", "at");
    private static final List<String> BP_TURNS = List.of("left", "right", "back");
    private static final List<String> BP_MOVES = List.of("forward", "backward", "left", "right");

    private static final SuggestionProvider<FabricClientCommandSource> BP_SUGGESTIONS =
            (ctx, builder) -> CompletableFuture.completedFuture(fillBpSuggestions(builder));

    /** 按已输入的词给出下一词的候选（动作名 / 模式 / 丢出目标 / 间隔 GT 等）。 */
    private static Suggestions fillBpSuggestions(SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        String[] parts = remaining.split(" ", -1);
        List<String> done = new ArrayList<>();
        for (int i = 0; i < parts.length - 1; i++) {
            if (!parts[i].isEmpty()) {
                done.add(parts[i]);
            }
        }
        String cur = parts[parts.length - 1];
        // action 是一个整体参数（greedyString），客户端选中补全时会用它替换从 action 开头到光标的整段文本，
        // 所以后面的候选项必须带上已经输入的前缀词，否则选 "continuous" 会把前面的 "attack " 冲掉
        String base = done.isEmpty() ? "" : String.join(" ", done) + " ";
        for (String opt : bpOptions(done)) {
            if (opt.startsWith(cur)) {
                builder.suggest(base + opt);
            }
        }
        return builder.build();
    }

    private static List<String> bpOptions(List<String> done) {
        if (done.isEmpty()) {
            return BP_ACTIONS;
        }
        String action = done.get(0);
        int n = done.size() - 1;
        switch (action) {
            case "attack", "use", "jump", "swapHands":
                if (n == 0) {
                    return BP_MODES;
                }
                return n == 1 && BP_NUMERIC_MODES.contains(done.get(1)) ? BP_GAPS : List.of();
            case "drop", "dropStack": {
                if (n == 0) {
                    List<String> opts = new ArrayList<>(List.of("all", "mainhand", "offhand"));
                    opts.addAll(BP_MODES);
                    return opts;
                }
                return n == 1 && BP_NUMERIC_MODES.contains(done.get(1)) ? BP_GAPS : List.of();
            }
            case "hotbar":
                return n == 0 ? List.of("1", "2", "3", "4", "5", "6", "7", "8", "9") : List.of();
            case "mount":
                return n == 0 ? List.of("anything") : List.of();
            case "look":
                return n == 0 ? BP_LOOK : List.of();
            case "turn":
                return n == 0 ? BP_TURNS : List.of();
            case "move":
                return n == 0 ? BP_MOVES : List.of();
            default:
                return List.of();
        }
    }

    private static void bpUsage(Minecraft mc) {
        feedback(mc, "§7[CY] 用法：/bp <范围|all> <player 动作...>（动作同 Carpet /player，Tab 可补全）");
        feedback(mc, "§7[CY] 攻击/使用/跳跃/丢弃/交换：<动作> [once|continuous|interval <gt>]，TIS 服另支持 after <gt> / perTick <n> / randomly");
        feedback(mc, "§7[CY] 丢弃：drop|dropStack <all|mainhand|offhand|槽位>（dropStack all 丢空背包）；其它：stop kill sneak unsneak sprint unsprint hotbar mount dismount look turn move");
    }

    private static String profileName(Player p) {
        return p.getGameProfile().getName();
    }

    private static void feedback(Minecraft mc, String msg) {
        mc.player.displayClientMessage(Component.literal(msg), false);
    }
}
