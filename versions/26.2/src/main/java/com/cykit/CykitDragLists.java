package com.cykit;

import com.cykit.mixin.JoinMultiplayerScreenAccessor;
import com.cykit.mixin.PackSelectionScreenAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * 列表拖动排序（移植 draggable_lists）：资源包列表、服务器列表各自独立开关。
 *
 * <p><b>为什么不读 {@code MouseHandler#isLeftPressed()}</b>：1.21.x 的
 * {@code MouseHandler#onButton} 里，只有 {@code mc.gui.screen() == null && overlay == null} 那一段才会
 * 更新 {@code isLeftPressed}；一旦打开界面它就恒为 false —— 而我们要拖的正是界面里的列表，
 * 所以那个判断永远是 false（这也是之前拖动完全不生效的原因）。
 * 现在直接问 GLFW 要物理按键状态（{@code glfwGetMouseButton}），与界面开不开无关。
 *
 * <p><b>服务器</b>：{@code ServerList#swap}（内部自带 save）+
 * {@code ServerSelectionList#updateOnlineServers} 重建行。按 ServerData 身份定位，
 * 所以列表里混进局域网条目也不会串行。
 *
 * <p><b>资源包</b>：走原版给方向键用的 {@code PackSelectionModel.Entry#moveUp/moveDown}
 * （内部改 {@code selected} 并回调 {@code populateLists} 刷新界面），
 * 顺序在关闭界面时由原版 {@code onClose() -> model.commit()} 落盘，这里不需要自己 commit。
 */
public final class CykitDragLists {

    /** 上一 tick 左键状态（自己维护，不用 MouseHandler 的） */
    private static boolean leftDown = false;
    /** 正在拖的服务器（按对象身份，避免索引错位） */
    private static ServerData dragServer = null;
    /** 正在拖的资源包 id */
    private static String dragPackId = null;
    /** 拖动发生在哪个列表上，避免跨界面残留 */
    private static Object dragOwner = null;
    /** 这次拖动是否真的挪过位置（只是点一下不算） */
    private static boolean dragMoved = false;

    private CykitDragLists() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(CykitDragLists::tick);
    }

    private static void tick(Minecraft mc) {
        boolean down = isLeftDown();
        boolean rising = down && !leftDown;
        leftDown = down;

        if (mc.gui.screen() == null) {
            reset();
            return;
        }

        double mx = guiX(mc);
        double my = guiY(mc);

        if (mc.gui.screen() instanceof JoinMultiplayerScreen screen) {
            if (!CykitValues.dragServers()) {
                reset();
                return;
            }
            tickServers(screen, mx, my, down, rising);
        } else if (mc.gui.screen() instanceof PackSelectionScreen screen) {
            if (!CykitValues.dragPacks()) {
                reset();
                return;
            }
            tickPacks(screen, mx, my, down, rising);
        } else {
            reset();
        }
    }

    private static void reset() {
        dragServer = null;
        dragPackId = null;
        dragOwner = null;
        dragMoved = false;
    }

    // ---------------- 服务器列表 ----------------

    private static void tickServers(JoinMultiplayerScreen screen, double mx, double my,
                                    boolean down, boolean rising) {
        JoinMultiplayerScreenAccessor acc = (JoinMultiplayerScreenAccessor) screen;
        ServerList servers = acc.cykit$servers();
        ServerSelectionList list = acc.cykit$serverList();
        if (servers == null || list == null) {
            reset();
            return;
        }

        ServerData hovered = serverAt(list, rowAt(list, mx, my));

        if (rising) {
            if (hovered != null) {
                dragServer = hovered;
                dragOwner = list;
                dragMoved = false;
            } else {
                reset();
            }
            return;
        }
        if (!down) {
            if (dragMoved && dragOwner == list) {
                CykitMod.log("服务器列表：已保存新顺序");
            }
            dragServer = null;
            dragOwner = null;
            return;
        }
        if (dragServer == null || dragOwner != list || hovered == null || hovered == dragServer) {
            return;
        }

        int from = indexOf(servers, dragServer);
        int to = indexOf(servers, hovered);
        if (from < 0 || to < 0 || from == to) {
            return;
        }
        servers.swap(from, to);
        list.updateOnlineServers(servers);
        dragMoved = true;
    }

    /** 行 → 在线服务器条目；局域网页眉或空白返回 null。 */
    private static ServerData serverAt(ServerSelectionList list, int row) {
        if (row < 0 || row >= list.children().size()) {
            return null;
        }
        if (list.children().get(row) instanceof ServerSelectionList.OnlineServerEntry entry) {
            return entry.getServerData();
        }
        return null;
    }

    private static int indexOf(ServerList servers, ServerData data) {
        for (int i = 0; i < servers.size(); i++) {
            if (servers.get(i) == data) {
                return i;
            }
        }
        return -1;
    }

    // ---------------- 资源包列表 ----------------

    private static void tickPacks(PackSelectionScreen screen, double mx, double my,
                                  boolean down, boolean rising) {
        PackSelectionScreenAccessor acc = (PackSelectionScreenAccessor) screen;
        PackSelectionModel model = acc.cykit$model();
        TransferableSelectionList list = acc.cykit$selectedList();
        if (model == null || list == null) {
            reset();
            return;
        }

        String hoveredId = packIdAt(list, rowAt(list, mx, my));

        if (rising) {
            if (hoveredId != null) {
                dragPackId = hoveredId;
                dragOwner = list;
                dragMoved = false;
            } else {
                reset();
            }
            return;
        }
        if (!down) {
            if (dragMoved && dragOwner == list) {
                CykitMod.log("资源包列表：已调整顺序（关闭界面时应用）");
            }
            dragPackId = null;
            dragOwner = null;
            return;
        }
        if (dragPackId == null || dragOwner != list || hoveredId == null
                || hoveredId.equals(dragPackId)) {
            return;
        }

        List<PackSelectionModel.Entry> entries = model.getSelected().toList();
        int cur = indexById(entries, dragPackId);
        int dst = indexById(entries, hoveredId);
        if (cur < 0 || dst < 0 || cur == dst) {
            return;
        }
        // 原版方向键的移动接口：每次一格，撞到固定位置（内置包）会自己停
        PackSelectionModel.Entry dragged = entries.get(cur);
        int delta = dst - cur;
        while (delta < 0 && dragged.canMoveUp()) {
            dragged.moveUp();
            delta++;
        }
        while (delta > 0 && dragged.canMoveDown()) {
            dragged.moveDown();
            delta--;
        }
        dragMoved = true;
    }

    private static String packIdAt(TransferableSelectionList list, int row) {
        if (row < 0 || row >= list.children().size()) {
            return null;
        }
        if (list.children().get(row) instanceof TransferableSelectionList.PackEntry entry) {
            return entry.getPackId();
        }
        return null;
    }

    private static int indexById(List<PackSelectionModel.Entry> entries, String id) {
        for (int i = 0; i < entries.size(); i++) {
            if (id.equals(entries.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    // ---------------- 工具 ----------------

    /** 物理左键状态（界面开着时 MouseHandler#isLeftPressed 恒为 false，只能直接问 GLFW）。 */
    private static boolean isLeftDown() {
        try {
            long window = GLFW.glfwGetCurrentContext();
            if (window != 0
                    && GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        // 鼠标被游戏锁住时（无界面）兜底
        return Minecraft.getInstance().mouseHandler.isLeftPressed();
    }

    /** 命中测试：返回鼠标所在行的索引，不在行内返回 -1。 */
    private static int rowAt(AbstractSelectionList<?> list, double mx, double my) {
        if (mx < list.getRowLeft() || mx > list.getRowRight()) {
            return -1;
        }
        int size = list.children().size();
        for (int i = 0; i < size; i++) {
            if (my >= list.getRowTop(i) && my <= list.getRowBottom(i)) {
                return i;
            }
        }
        return -1;
    }

    /** 鼠标窗口坐标 → GUI 坐标。 */
    private static double guiX(Minecraft mc) {
        int screenWidth = Math.max(1, mc.getWindow().getScreenWidth());
        return mc.mouseHandler.xpos() * (double) mc.getWindow().getGuiScaledWidth() / screenWidth;
    }

    private static double guiY(Minecraft mc) {
        int screenHeight = Math.max(1, mc.getWindow().getScreenHeight());
        return mc.mouseHandler.ypos() * (double) mc.getWindow().getGuiScaledHeight() / screenHeight;
    }
}
