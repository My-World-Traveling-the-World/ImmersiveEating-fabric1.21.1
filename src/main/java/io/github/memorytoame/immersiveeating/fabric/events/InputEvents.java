package io.github.memorytoame.immersiveeating.fabric.events;

import io.github.memorytoame.immersiveeating.fabric.Food;
import io.github.memorytoame.immersiveeating.fabric.additions.definiton.FoodDefinitionManager;
import io.github.memorytoame.immersiveeating.fabric.client.key.ModKeyMappings;
import io.github.memorytoame.immersiveeating.fabric.network.packet.AnimationPacket;
import io.github.memorytoame.immersiveeating.fabric.utils.AnimationUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * 输入处理：按 G 键手动播动画、动画期间锁物品栏与鼠标。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * <ul>
 *   <li>按键 {@code InputEvent.Key}：Fabric 没有等价的客户端按键事件。
 *       改由 {@link #onClientTick(Minecraft)} 每 tick 调
 *       {@code ModKeyMappings.ANIMATION.consumeClick()}
 *       —— Fabric 的 {@code KeyMapping} 本身就带 {@code consumeClick()}，
 *       这是社区通行做法，语义与上游的 {@code InputEvent.Key} 一致。</li>
 *   <li>滚轮 {@code InputEvent.MouseScrollingEvent}：动画期间锁住物品栏切换。
 *       1.21.1 的 {@code MouseHandler.onScroll} 是私有的，
 *       改由新 mixin {@code MouseHandlerMixin} 拦截。</li>
 *   <li>鼠标按键 {@code InputEvent.MouseButton.Pre}：同上，
 *       由 {@code MouseHandlerMixin} 处理左键（打断动画）与右键（吃掉原版使用）。</li>
 * </ul>
 *
 * <p>{@code ClientTickEvent.Post} 的部分直接保留为 {@link #onClientTick}，
 * 由 {@code ClientSetup} 驱动。</p>
 */
public final class InputEvents {

    public static float debugX = -1.5F;
    public static float debugY = 0.05F;
    public static float debugZ = -0.3F;

    private InputEvents() {
    }

    /**
     * 每 tick：处理手动播放动画的按键。
     *
     * <p>上游挂在 {@code InputEvent.Key} 上（按键事件驱动）；
     * 本移植改为 tick 轮询 {@code consumeClick()}，行为等价。</p>
     */
    public static void onClientTick(Minecraft mc) {
        if (ModKeyMappings.ANIMATION.consumeClick()) {
            // ══════════ 诊断 ⑤：按键确实被识别 ══════════
            // 有这行 = 按键绑定正常工作（说明 KeyBindingHelper 注册成功）；
            // 没有这行 = 按键没注册或被别的 mod 抢了。
            Food.LOGGER.info("[ImmersiveEating] 按下 U 键（key.food.animation 被触发）");
            if (AnimationUtils.isAnimationLocked()) {
                Food.LOGGER.info("[ImmersiveEating] 但动画已锁定，忽略本次按键");
                return;
            }
            if (mc.player != null) {
                try {
                    ItemStack stack = mc.player.getMainHandItem();
                    Food.LOGGER.info("[ImmersiveEating] 手持 {} | 在列表中={} | isEmpty={}",
                            stack.isEmpty() ? "(空手)" : BuiltInRegistries.ITEM.getKey(stack.getItem()),
                            !stack.isEmpty() && FoodDefinitionManager.init_ItemList.contains(stack.getItem()),
                            stack.isEmpty());
                    if (!stack.isEmpty() && FoodDefinitionManager.init_ItemList.contains(stack.getItem())) {
                        AnimationUtils.temp = stack.copy();
                        AnimationUtils.lockedHotbarSlot = mc.player.getInventory().selected;
                        ClientPlayNetworking.send(new AnimationPacket());
                        Food.LOGGER.info("[ImmersiveEating] 已发送 AnimationPacket，锁定栏位 {}",
                                AnimationUtils.lockedHotbarSlot);
                    }
                } catch (Exception exception) {
                    exception.printStackTrace();
                }
            }
        }

        if (Food.DEBUG) {
            handleDebugKeys();
        }

        onClientTickPost(mc);
    }

    /**
     * 上游 {@code ClientTickEvent.Post} 里的另一半逻辑：
     * 维护动画锁、在 GUI / 非第一人称时暂停、以及消耗状态同步。
     */
    private static void onClientTickPost(Minecraft mc) {
        if (mc.player == null) {
            AnimationUtils.lockedHotbarSlot = -1;
            AnimationUtils.wasEatAnimationPlaying = false;
            return;
        }
        AnimationUtils.updateCustomUseState(mc);
        if ((mc.screen != null && !(mc.screen instanceof ChatScreen))
                || !mc.options.getCameraType().isFirstPerson()) {
            // 玩家进入 GUI / 非第一人称：正常暂停动画并解锁物品栏
            if (AnimationUtils.isAnimationLocked()) {
                AnimationUtils.stopAnimationControl();
            }
            return;
        }
        // 检查是否还在播动画；没播但锁还在 → 走正常暂停流程（防止动画没了锁还在）
        AnimationUtils.checkEatAnimationState();
        if (AnimationUtils.isAnimationLocked()) {
            mc.player.getInventory().selected = AnimationUtils.lockedHotbarSlot;
        } else {
            AnimationUtils.lockedHotbarSlot = -1;
        }
    }

    /**
     * 滚轮：动画期间锁住物品栏切换。
     *
     * @return true 表示取消这次滚动。
     */
    public static boolean onMouseScroll() {
        return AnimationUtils.isAnimationLocked();
    }

    /**
     * 鼠标按键按下。
     *
     * @return true 表示取消这次按键。
     */
    public static boolean onMouseButton(int button, int action, Minecraft mc) {
        if (action != GLFW.GLFW_PRESS) {
            return false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && AnimationUtils.isAnimationLocked()) {
            // 左键取消动画
            AnimationUtils.stopAnimationControl();
            // 上游此处 event.setCanceled(true) 是注释掉的，保持一致：不取消。
            return false;
        }
        if (AnimationUtils.isAnimationLocked() && mc.options.keyUse.matchesMouse(button)) {
            return true;
        }
        return false;
    }

    /** 排障用的调试按键处理（默认关闭，见 Food.DEBUG）。 */
    private static void handleDebugKeys() {
        // 上游用 InputEvent.Key 的 key/action；这里没有该事件，
        // 调试键改由 KeyboardHandlerMixin 转发，见该类。
    }

    /** 调试按键（供 KeyboardHandlerMixin 调用）。 */
    public static void onDebugKey(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_I -> debugX += 0.05F;
            case GLFW.GLFW_KEY_O -> debugY += 0.05F;
            case GLFW.GLFW_KEY_P -> debugZ += 0.05F;
            case GLFW.GLFW_KEY_J -> debugX -= 0.05F;
            case GLFW.GLFW_KEY_K -> debugY -= 0.05F;
            case GLFW.GLFW_KEY_L -> debugZ -= 0.05F;
            default -> {
                return;
            }
        }
        System.out.println("translate = " + debugX + "," + debugY + "," + debugZ);
    }
}
