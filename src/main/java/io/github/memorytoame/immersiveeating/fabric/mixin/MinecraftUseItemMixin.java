package io.github.memorytoame.immersiveeating.fabric.mixin;

import io.github.memorytoame.immersiveeating.fabric.events.GameplayEvents;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 右键使用物品时触发进食动画。
 *
 * <h2>为什么需要这个 mixin</h2>
 * 上游（NeoForge）用 {@code PlayerInteractEvent.RightClickItem}。
 * <b>Fabric 没有等价的客户端右键物品事件</b>
 * （{@code UseItemCallback} 是服务端的，触发时物品已开始使用，太晚）。
 *
 * <p>所以拦 {@code Minecraft.startUseItem()} 的 HEAD：返回 true
 * （表示已接管）就 {@code cancel()}，原版使用流程不会启动。</p>
 *
 * <p>{@code require = 0}：这是可选增强，挂不上也不该崩。</p>
 */
@Mixin(Minecraft.class)
public abstract class MinecraftUseItemMixin {

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void food$onStartUseItem(CallbackInfo ci) {
        if (GameplayEvents.onRightClickUse()) {
            ci.cancel();
        }
    }
}
