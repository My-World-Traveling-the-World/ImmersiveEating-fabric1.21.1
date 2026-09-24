package io.github.memorytoame.immersiveeating.fabric.mixin;

import io.github.memorytoame.immersiveeating.fabric.events.InputEvents;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 鼠标事件转发。
 *
 * <h2>为什么需要这个 mixin</h2>
 * 上游（NeoForge）用 {@code InputEvent.MouseScrollingEvent}
 * 与 {@code InputEvent.MouseButton.Pre} 两个事件处理：
 * <ul>
 *   <li>动画期间锁住滚轮（不让切换物品栏）</li>
 *   <li>动画期间左键打断动画、右键吃掉原版使用</li>
 * </ul>
 * <b>Fabric 没有鼠标事件 API</b>，所以改为 mixin 拦
 * {@code MouseHandler.onScroll} / {@code MouseHandler.onPress}。
 *
 * <p>两者都是私有方法；用 {@code @Inject} + {@code cancellable} 实现
 * 「取消这次事件」，等价于上游的 {@code event.setCanceled(true)}。</p>
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    /** 滚轮：动画期间锁住物品栏切换。 */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void food$lockScrollDuringAnimation(long windowPointer, double xOffset, double yOffset,
                                                CallbackInfo ci) {
        if (InputEvents.onMouseScroll()) {
            ci.cancel();
        }
    }

    /** 鼠标按键：左键打断动画，右键在动画期间被吃掉。 */
    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true, require = 0)
    private void food$handleMouseButton(long windowPointer, int button, int action, int modifiers,
                                        CallbackInfo ci) {
        if (InputEvents.onMouseButton(button, action, Minecraft.getInstance())) {
            ci.cancel();
        }
    }
}
