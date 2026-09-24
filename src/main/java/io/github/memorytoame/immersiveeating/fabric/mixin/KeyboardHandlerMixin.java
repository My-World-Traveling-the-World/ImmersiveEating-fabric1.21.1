package io.github.memorytoame.immersiveeating.fabric.mixin;

import io.github.memorytoame.immersiveeating.fabric.Food;
import io.github.memorytoame.immersiveeating.fabric.events.InputEvents;
import io.github.memorytoame.immersiveeating.fabric.utils.AnimationUtils;
import net.minecraft.client.KeyboardHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 键盘事件：动画期间禁止切换物品栏（数字键 1-9）。
 *
 * <h2>移植说明</h2>
 * 这个 mixin 本身就拦的是**原版** {@code KeyboardHandler}，
 * 不依赖 NeoForge，所以几乎原样保留。
 *
 * <p>顺带承担一个上游职责：NeoForge 的 {@code InputEvent.Key} 会转发
 * 「按下」事件，上游用它做排障键（IJKLMNOP 调平移量）。
 * Fabric 没有该事件，所以在这里转发给 {@link InputEvents#onDebugKey(int)}，
 * 仅当 {@code Food.DEBUG} 打开时生效。</p>
 */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void food$blockHotbarKeys(long windowPointer, int key, int scanCode, int action,
                                      int modifiers, CallbackInfo ci) {
        // 上游：动画播放期间禁止切换物品栏
        if (AnimationUtils.lockedHotbarSlot >= 0 && key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            ci.cancel();
            return;
        }
        // 排障键转发（上游挂在 InputEvent.Key 上）
        if (Food.DEBUG && action == GLFW.GLFW_PRESS) {
            InputEvents.onDebugKey(key);
        }
    }
}
