package com.cykit;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import top.hendrixshen.magiclib.api.malilib.config.MagicConfigHandler;
import top.hendrixshen.magiclib.api.malilib.config.MagicConfigManager;
import top.hendrixshen.magiclib.impl.malilib.config.MagicConfigHandlerImpl;
import top.hendrixshen.magiclib.impl.malilib.config.gui.MagicConfigGui;

import fi.dy.masa.malilib.config.ConfigManager;
import fi.dy.masa.malilib.event.InitializationHandler;
import fi.dy.masa.malilib.interfaces.IInitializationHandler;
import fi.dy.masa.malilib.registry.Registry;
import fi.dy.masa.malilib.util.data.ModInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** 客户端入口：把 Carpet finder 的聊天输出转成世界里的高亮框。 */
public class CykitMod implements ClientModInitializer {

    public static final String MOD_ID = "cykit";
    public static final String PREFIX = "[CY] ";
    public static final HighlightStore STORE = new HighlightStore();

    /** 最近的若干条聊天原文，供调试排查格式不匹配 */
    public static final Deque<String> RECENT = new ArrayDeque<>();
    private static final int RECENT_MAX = 12;

    /** 本轮的物品名，用于聊天提示 */
    public static String lastPredicate = null;
    public static int matchedThisRun = 0;

    private static final MagicConfigHandler CONFIG_HANDLER =
            new MagicConfigHandlerImpl(CykitOptions.MANAGER, 1);

    @Override
    public void onInitializeClient() {
        // 1) 扫描 CykitOptions 里所有 @Config 字段并注册到 MagicLib 的配置管理器
        MagicConfigManager manager = CykitOptions.MANAGER;
        manager.parseConfigClass(CykitOptions.class);

        // 2) 热键回调（MagicLib 会把热键注册进 MaLiLib 的输入处理，按住就触发）
        MagicConfigManager.setHotkeyCallback(CykitOptions.openConfig, () -> {
            if (mc().gui.screen() == null) {
                openConfig(null);
            }
        }, true);
        // 清空 finder 高亮
        MagicConfigManager.setHotkeyCallback(CykitOptions.clearHighlights, () -> STORE.clear(), true);
        // 假人（Carpet /player 命令封装）
        CykitFakePlayers.register();
        // 3) 配置存盘 + 界面注册放在 MaLiLib 初始化完成之后（和 OMC 一致）
        InitializationHandler.getInstance().registerInitializationHandler(new IInitializationHandler() {
            @Override
            public void registerModHandlers() {
                ConfigManager.getInstance().registerConfigHandler(MOD_ID, CONFIG_HANDLER);
                Registry.CONFIG_SCREEN.registerConfigScreenFactory(new ModInfo(
                        MOD_ID, "CYKit", () -> new CykitMaliConfigs(null)));
            }
        });

        // 4) 时长/条数实时同步给结果仓库（顺带放两个调试开关：-Dcykit.autogui / -Dcykit.autoshot）
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CykitValues.syncStore();
            CykitBotStorage.Job.tick(client);
            CykitBotStockWatcher.tick(client);
            debugHooks(client);
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) {
                return;
            }
            handleChat(message.getString());
        });

        // 26.3 起世界渲染由 LevelRenderEvents.BEFORE_GIZMOS 挂钩（gizmos 系统）
        CykitRenderer.register();
        CykitHud.register();
        CykitFeatures.register();
        CykitAutoEat.register();
        CykitDragLists.register();

        log("loaded (MagicLib 配置): 配置界面走 MagicConfigGui，分类 = "
                + CykitOptions.CAT_FINDER + " / " + CykitOptions.CAT_FEATURES + " / " + CykitOptions.CAT_FAKE);
    }

    private static boolean autoGuiDone = false;
    private static int shotTicks = 0;
    private static boolean shotDone = false;
    private static final boolean DEBUG_AUTO_GUI = Boolean.getBoolean("cykit.autogui");
    private static final String DEBUG_AUTO_SHOT = System.getProperty("cykit.autoshot", "");

    /** 仅调试用：-Dcykit.autogui 自动开界面、-Dcykit.autoshot=<路径> 自动截图（绕过窗口遮挡）。 */
    private static void debugHooks(Minecraft mc) {
        if (DEBUG_AUTO_GUI && !autoGuiDone
                && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen) {
            autoGuiDone = true;
            openConfig(null);
        }
        String shotPath = DEBUG_AUTO_SHOT;
        if (!shotPath.isEmpty() && !shotDone
                && mc.gui.screen() instanceof CykitMaliConfigs && ++shotTicks == 120) {
            shotDone = true;
            try {
                java.io.File out = "true".equals(shotPath)
                        ? new java.io.File("cytool-gui-shot.png") : new java.io.File(shotPath);
                net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), img -> {
                    try {
                        if (out.getParentFile() != null) {
                            java.nio.file.Files.createDirectories(out.getParentFile().toPath());
                        }
                        img.writeToFile(out);
                        log("已保存 " + out.getAbsolutePath());
                    } catch (Exception e) {
                        log("截图写入失败: " + e);
                    }
                });
            } catch (Throwable t) {
                log("截图失败: " + t);
            }
        }
    }

    /** /cfh reload 用：让 MagicLib 重新读一遍配置。 */
    public static void reloadConfig() {
        CONFIG_HANDLER.load();
        CykitValues.syncStore();
    }

    /** /cfh 改完值之后落盘。 */
    public static void saveConfig() {
        CONFIG_HANDLER.save();
    }

    /** 打开配置界面（MagicLib / OMC 同款）。 */
    public static net.minecraft.client.gui.screens.Screen openConfig(
            net.minecraft.client.gui.screens.Screen parent) {
        net.minecraft.client.gui.screens.Screen screen = new CykitMaliConfigs(parent);
        mc().gui.setScreen(screen);
        return screen;
    }

    public static boolean hasMaliLib() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("malilib");
    }

    public static boolean hasMagicLib() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("magiclib");
    }

    public static Minecraft mc() {
        return Minecraft.getInstance();
    }

    /** 当前维度 id */
    public static String dimensionId() {
        ClientLevel level = mc().level;
        return level == null ? "minecraft:overworld" : level.dimension().identifier().toString();
    }

    /** 处理一条聊天（命令反馈）文本。 */
    public static void handleChat(String raw) {
        String line = FinderParse.clean(raw);
        if (line.isEmpty() || line.startsWith(PREFIX.trim())) {
            return;
        }
        if (line.contains("[")) {
            RECENT.addLast(line);
            while (RECENT.size() > RECENT_MAX) {
                RECENT.removeFirst();
            }
        }
        if (!CykitValues.enabled()) {
            return;
        }

        if (FinderParse.isNewRun(line)) {
            // 新一轮 /finder：清掉上一批，避免坐标堆积
            if (STORE.size() > 0) {
                STORE.reset();
                matchedThisRun = 0;
            }
            String pred = guessPredicate(line);
            if (pred != null) {
                lastPredicate = pred;
            }
        }

        FinderParse.Parsed p = FinderParse.parse(line);
        if (p == null) {
            if (CykitValues.debug() && line.contains("[")) {
                log("未识别: " + line);
            }
            return;
        }

        long now = System.currentTimeMillis();
        boolean entityTarget = hasContainerEntity(p.x(), p.y(), p.z());
        boolean isNew = STORE.add(p.x(), p.y(), p.z(), dimensionId(), p.label(), p.count(),
                p.kind(), entityTarget, now);
        STORE.prune(now);
        if (isNew) {
            matchedThisRun++;
            if (CykitValues.announce()) {
                // 真的打到聊天栏（以前只写控制台，名字却叫「聊天提示」）
                String body = String.format("%s [%d, %d, %d]%s",
                        p.label(), p.x(), p.y(), p.z(),
                        p.count() == null ? "" : "  ×" + p.count());
                announceRaw(body);
                log(body);
            }
        } else if (CykitValues.debug()) {
            log("刷新: " + p.label() + " [" + p.x() + ", " + p.y() + ", " + p.z() + "]");
        }
    }

    /** 该格里是否有容器类实体（矿车/展示框/掉落物），用来决定这条结果画实体还是画方块。 */
    private static boolean hasContainerEntity(int x, int y, int z) {
        if (mc().level == null) {
            return false;
        }
        net.minecraft.world.phys.AABB scan =
                new net.minecraft.world.phys.AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0).inflate(0.1);
        List<net.minecraft.world.entity.Entity> found = mc().level.getEntities(
                (net.minecraft.world.entity.Entity) null, scan,
                e -> !(e instanceof net.minecraft.world.entity.player.Player)
                        && (e instanceof net.minecraft.world.entity.decoration.ItemFrame
                            || e instanceof net.minecraft.world.entity.item.ItemEntity
                            || e instanceof net.minecraft.world.entity.vehicle.ContainerEntity));
        return !found.isEmpty();
    }

    /** "在周围5个容器中找到了12个钻石" / "Found 12 stacks of Diamond in 5 nearby containers" */
    private static String guessPredicate(String line) {
        String s = line;
        int i = s.indexOf("找到了");
        if (i > 0) {
            String tail = s.substring(i + 3);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\d+\\s*(?:个|组)(.+)$").matcher(tail);
            if (m.find()) {
                return m.group(1).trim();
            }
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?i)found\\s+\\d+\\s+\\S+(?:\\s+\\S+)?\\s+of\\s+(.+?)\\s+in\\b")
                .matcher(s);
        if (m.find()) {
            return m.group(1).trim();
        }
        return null;
    }

    public static void announceRaw(String text) {
        if (mc().player != null) {
            mc().player.sendSystemMessage(Component.literal(PREFIX).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(text).withStyle(ChatFormatting.WHITE)));
        }
    }

    /** 控制台/日志：用户反馈过「改了不生效」，所以关键路径都留日志。 */
    public static void log(String text) {
        System.out.println("[CY] " + text);
    }

    public static void sendCommand(String cmd) {
        if (mc().player != null && mc().player.connection != null) {
            mc().player.connection.sendCommand(cmd);
        }
    }

    public static List<HighlightTarget> visibleTargets() {
        List<HighlightTarget> all = STORE.snapshot();
        String dim = dimensionId();
        List<HighlightTarget> out = new ArrayList<>();
        for (HighlightTarget t : all) {
            if (t.dimension.equals(dim)) {
                out.add(t);
            }
        }
        return out;
    }
}
