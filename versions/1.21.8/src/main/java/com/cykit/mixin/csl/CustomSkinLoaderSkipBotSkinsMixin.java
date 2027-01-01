package com.cykit.mixin.csl;

import com.cykit.CykitValues;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.Map;

/**
 * 完全跳过假人皮肤查询（可选联动，装 CustomSkinLoader 才生效）。
 *
 * <p>Carpet 假人没有真实账号，CustomSkinLoader 却会为它们逐个向所有皮肤站发请求，
 * 在大服里就是几百个必败的 HTTP 请求 + 大量日志。开启 skipBotSkins（默认关）后，
 * 对识别为假人的 GameProfile 直接返回空档案/空贴图表，不查缓存、不建线程、不发请求，
 * 假人使用默认皮肤；真人的皮肤照常加载。
 *
 * <p>假人判定：CYKit 自己生成的 ai&lt;序号&gt; 名字、botPrefix 前缀名字、
 * 玩家列表里延迟为 0ms 的条目；自己的游戏档案永远跳过这条规则。
 */
@Mixin(targets = "customskinloader.CustomSkinLoader", remap = false)
public abstract class CustomSkinLoaderSkipBotSkinsMixin {

    /** customskinloader.profile.UserProfile.NULL（空档案），反射获取以避免编译期依赖。 */
    @Unique
    private static volatile Object cykit$emptyProfile;

    @Unique
    private static Object cykit$emptyProfile() {
        Object p = cykit$emptyProfile;
        if (p == null) {
            try {
                Class<?> cls = Class.forName("customskinloader.profile.UserProfile");
                p = cls.getField("NULL").get(null);
                cykit$emptyProfile = p;
            } catch (Throwable t) {
                return null;
            }
        }
        return p;
    }

    @Unique
    private static boolean cykit$isBotProfile(GameProfile profile) {
        if (profile == null || !CykitValues.skipBotSkins()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return false;
        }
        String name = profile.getName();
        if (name == null || name.isEmpty()) {
            return false;
        }
        // 自己的档案永远正常加载
        if (mc.getUser() != null && name.equals(mc.getUser().getName())) {
            return false;
        }
        // botPrefix 前缀（默认 bot_）
        String prefix = CykitValues.botPrefix();
        if (prefix != null && !prefix.isEmpty() && name.startsWith(prefix)) {
            return true;
        }
        // 假人全物品生成的 ai<序号> / ai<序号>_<k>
        if (name.matches("ai\\d+(_\\d+)?")) {
            return true;
        }
        // 玩家列表里延迟 0ms 的条目（Carpet 假人没有真实连接）
        ClientPacketListener conn = mc.getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(profile.getId());
            if (info != null && info.getLatency() == 0) {
                return true;
            }
        }
        return false;
    }

    @Inject(method = "loadProfile", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void cykit$skipBotLoadProfile(GameProfile profile, CallbackInfoReturnable<Object> cir) {
        if (!cykit$isBotProfile(profile)) {
            return;
        }
        Object empty = cykit$emptyProfile();
        if (empty != null) {
            cir.setReturnValue(empty);
        }
    }

    @Inject(method = "loadProfile0", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void cykit$skipBotLoadProfile0(GameProfile profile, boolean bl,
                                                  CallbackInfoReturnable<Object> cir) {
        if (!cykit$isBotProfile(profile)) {
            return;
        }
        Object empty = cykit$emptyProfile();
        if (empty != null) {
            cir.setReturnValue(empty);
        }
    }

    @SuppressWarnings("rawtypes")
    @Inject(method = "loadProfileFromCache", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void cykit$skipBotProfileFromCache(GameProfile profile, CallbackInfoReturnable<Map> cir) {
        if (!cykit$isBotProfile(profile)) {
            return;
        }
        cir.setReturnValue(Collections.emptyMap());
    }
}
