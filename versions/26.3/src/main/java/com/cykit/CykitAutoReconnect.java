package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * 自动重连（对应 TweakMyClient 的 autoReconnect）：
 *
 * - {@code ConnectScreenMixin} 在每次开始连接时把「地址 / ServerData / quickPlay / TransferState」记下来；
 * - {@code DisconnectedScreenMixin} 在断线界面出现时启动倒计时；
 * - 每 tick 递减，倒计时归零且人还停在断线界面 → 直接重新连接。
 */
public final class CykitAutoReconnect {

    private static ServerAddress address;
    private static ServerData serverData;
    private static boolean quickPlay;
    private static TransferState transferState;

    /** 剩余 tick，<=0 表示没有在倒计时 */
    private static int remaining = 0;

    private CykitAutoReconnect() {
    }

    /** 由 ConnectScreenMixin 调用。 */
    public static void capture(ServerAddress addr, ServerData data, boolean quick, TransferState state) {
        address = addr;
        serverData = data;
        quickPlay = quick;
        transferState = state;
        remaining = 0;
    }

    /** 由 DisconnectedScreenMixin 调用：开始倒计时。 */
    public static void schedule(int seconds) {
        // 断线界面窗口缩放会重复触发 init：已经在倒计时就不重置剩余时间
        if (remaining > 0) {
            return;
        }
        remaining = Math.max(1, seconds) * 20;
        CykitMod.log("自动重连：将在 " + seconds + " 秒后重连"
                + (serverData == null ? "（没有上一次的服务器信息）" : " " + serverData.ip));
    }

    public static void tick(Minecraft mc) {
        if (remaining <= 0) {
            return;
        }
        if (!(mc.gui.screen() instanceof DisconnectedScreen)) {
            // 玩家自己回到了别的界面，取消倒计时
            remaining = 0;
            return;
        }
        if (--remaining > 0) {
            return;
        }
        if (address == null || serverData == null) {
            CykitMod.log("自动重连失败：没有记录到上一次的服务器地址");
            return;
        }
        CykitMod.log("自动重连：连接 " + serverData.ip);
        ConnectScreen.startConnecting((Screen) null, mc, address, serverData, quickPlay, transferState);
    }
}
