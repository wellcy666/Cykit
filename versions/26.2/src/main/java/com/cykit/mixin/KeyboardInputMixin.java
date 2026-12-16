package com.cykit.mixin;

import com.cykit.CykitValues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 始终潜行（Tweakeroo「永久潜行 / tweakPermanentSneak」的移植）。
 *
 * <p>1.21.11 的 {@code LocalPlayer#isShiftKeyDown()} 直接读 {@code input.keyPresses.shift()}：
 *
 * <pre>
 * public boolean isShiftKeyDown() {
 *     return this.input.keyPresses.shift();   // ← 姿态、发包、潜行减速全看这一位
 * }
 * </pre>
 *
 * <p>所以每 tick 在 {@code KeyboardInput#tick()} 算完按键后，把 shift 位钉成 true 就能一直潜行。
 * 这里用 {@code @At("TAIL")} 而不是 Tweakeroo 的「PUTFIELD 之后」：
 * {@code keyPresses} 的字节码属主是 {@code KeyboardInput}（字段其实声明在 {@code ClientInput}），
 * 直接写 FIELD 注入点容易因为属主不匹配而 apply 失败；TAIL 位于 {@code moveVector} 计算之后，
 * 而 {@code moveVector} 只由 WASD 决定、和 shift 无关，所以效果完全一致。
 *
 * <p>界面打开时 {@code LocalPlayer#aiStep} 仍然每 tick 调 {@code input.tick()}，
 * 所以 {@code alwaysSneakInGui} 打开时 GUI 里也照样潜行（对应 Tweakeroo 的
 * {@code permanentSneakAllowInGUIs}）。
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {

    @Inject(method = "tick", at = @At("TAIL"))
    private void cykit$alwaysSneak(CallbackInfo ci) {
        if (!CykitValues.alwaysSneak()) {
            return;
        }
        // 界面里是否也生效（默认开）
        if (!CykitValues.alwaysSneakInGui() && Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        Input keys = this.keyPresses;
        if (keys == null || keys.shift()) {
            return;
        }
        // 顺序：forward, backward, left, right, jump, shift, sprint
        this.keyPresses = new Input(keys.forward(), keys.backward(), keys.left(),
                keys.right(), keys.jump(), true, keys.sprint());
    }
}
