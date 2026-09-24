package io.github.memorytoame.immersiveeating.fabric.events;

import io.github.memorytoame.immersiveeating.fabric.additions.definiton.FoodDefinitionManager;
import io.github.memorytoame.immersiveeating.fabric.config.Config;
import io.github.memorytoame.immersiveeating.fabric.network.packet.AnimationPacket;
import io.github.memorytoame.immersiveeating.fabric.utils.AnimationUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * 右键也能触发进食动画。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游用 {@code PlayerInteractEvent.RightClickItem}（NeoForge 事件）。
 * <b>Fabric 没有等价的客户端右键物品事件</b> ——
 * {@code UseItemCallback} 是服务端回调，触发时物品已经开始使用，太晚了。
 *
 * <p>所以本移植改为挂在一个新 mixin（{@code MinecraftUseItemMixin}）上：
 * 它在 {@code Minecraft.startUseItem()} 的 HEAD 处调用
 * {@link #onRightClickUse()}，返回 true 表示"已接管，取消原版使用"。</p>
 *
 * <p>判定与上游逐字一致：动画进行中 → 取消；手持自定义食物且配置开启 →
 * 取消原版、记下临时物品与锁定栏位、发包让服务端播动画。</p>
 */
public final class GameplayEvents {

    private GameplayEvents() {
    }

    /** 由 {@code ClientSetup} 调用（保留上游的注册调用形状）。 */
    public static void register() {
        // 逻辑挂在 MinecraftUseItemMixin 上，这里无需再做注册。
    }

    /**
     * 玩家右键使用物品时调用。
     *
     * @return true 表示取消原版使用流程。
     */
    public static boolean onRightClickUse() {
        if (AnimationUtils.isAnimationLocked()) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !Config.isEnableRightButton()) {
            return false;
        }
        try {
            ItemStack stack = mc.player.getMainHandItem();
            if (!stack.isEmpty() && FoodDefinitionManager.init_ItemList.contains(stack.getItem())) {
                AnimationUtils.temp = stack.copy();
                AnimationUtils.lockedHotbarSlot = mc.player.getInventory().selected;
                ClientPlayNetworking.send(new AnimationPacket());
                return true;
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
        return false;
    }
}
