package io.github.memorytoame.immersiveeating.fabric.client;

import io.github.memorytoame.immersiveeating.fabric.Food;
import io.github.memorytoame.immersiveeating.fabric.additions.Empty;
import io.github.memorytoame.immersiveeating.fabric.additions.definiton.FoodDefinitionManager;
import io.github.memorytoame.immersiveeating.fabric.client.key.ModKeyMappings;
import io.github.memorytoame.immersiveeating.fabric.command.CommandEvents;
import io.github.memorytoame.immersiveeating.fabric.events.GameplayEvents;
import io.github.memorytoame.immersiveeating.fabric.events.InputEvents;
import io.github.memorytoame.immersiveeating.fabric.events.FirstPersonModEvents;
import io.github.memorytoame.immersiveeating.fabric.utils.AnimationUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackType;

/**
 * 客户端初始化。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游把这些散在 4 个 {@code &#64;EventBusSubscriber} 类里，靠 NeoForge 事件总线驱动。
 * Fabric 没有事件总线，改为在 {@link ClientModInitializer} 里注册回调：
 *
 * <pre>
 * NeoForge 事件                             本移植改用
 * ────────────────────────────────────────  ────────────────────────────────────────────
 * FMLClientSetupEvent                       onInitializeClient() 直接执行
 * RegisterClientReloadListenersEvent        ResourceManagerHelper.registerReloadListener
 * RegisterKeyMappingsEvent                  KeyBindingHelper.registerKeyBinding
 * ClientTickEvent.Post                      ClientTickEvents.END_CLIENT_TICK
 * ClientPlayerNetworkEvent.LoggingIn        ClientPlayConnectionEvents.JOIN
 * ClientPlayerNetworkEvent.LoggingOut       ClientPlayConnectionEvents.DISCONNECT
 * ViewportEvent.ComputeCameraAngles          → CameraMixin（Fabric 无对应事件，见该类注释）
 * InputEvent.* (键/鼠标/滚轮)                 → InputEvents + 键鼠 mixin
 * PlayerInteractEvent.RightClickItem         → FallbackUseItemCallback（见 GameplayEvents）
 * RegisterCommandsEvent                      CommandRegistrationCallback
 * </pre>
 *
 * <p>三个原 NeoForge 事件类（{@code InputEvents} / {@code GameplayEvents} /
 * {@code FirstPersonModEvents}）的注解已移除，改为由本类在对应回调里显式驱动，
 * 保持调用顺序与上游一致。</p>
 */
public class ClientSetup implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // ── ① FMLClientSetupEvent：注入客户端钩子 ──
        Empty.setClientHooks(
                stack -> AnimationUtils.playCustomUseReequipAnimation(Minecraft.getInstance(), stack),
                CameraShake::trigger,
                () -> {
                    Minecraft mc = Minecraft.getInstance();
                    return mc.player == null ? net.minecraft.world.item.ItemStack.EMPTY : mc.player.getMainHandItem();
                },
                () -> AnimationUtils.temp = null,
                () -> AnimationUtils.lockedHotbarSlot = -1,
                () -> Minecraft.getInstance().player.getMainHandItem().getItem()
        );

        // ── ② 食物定义重载监听 ──
        // 诊断 ③：确认监听器注册这一步有没有执行。
        // 若日志【没有】这行，说明 onInitializeClient 压根没跑（entrypoint 配错）。
        Food.LOGGER.info("[ImmersiveEating] ClientSetup.onInitializeClient 执行 —— 注册食物定义监听器");
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new FoodDefinitionManager());
        Food.LOGGER.info("[ImmersiveEating] 食物定义监听器注册完成");

        // ── ③ 按键绑定 ──
        KeyBindingHelper.registerKeyBinding(ModKeyMappings.ANIMATION);

        // ── ④ 右键触发动画（上游 PlayerInteractEvent.RightClickItem）──
        GameplayEvents.register();

        // ── ⑤ 每条客户端 tick ──
        // 上游在三个类里各自订阅了 tick，这里按相对顺序统一驱动。
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CameraShake.onClientTick();
            InputEvents.onClientTick(client);
            FirstPersonModEvents.onClientTick(client);
        });

        // ── ⑥ 命令注册 ──
        //
        // ⚠️ 必须在 onInitializeClient 里**只注册一次**，不能放进 JOIN 回调：
        // CommandRegistrationCallback.EVENT 是**全局事件**，
        // 每次 JOIN 都 register 一次会让监听器越堆越多
        // （进出几次世界后同一条命令被注册多遍，
        //   可能触发 Brigadier 的重复节点异常或命令执行多次）。
        // 它由服务端 dispatcher 重建时自动触发，本身不需要我们按世界注册。
        CommandEvents.register();

        // ── ⑦ 进入 / 离开世界 ──
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> CameraShake.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            CameraShake.reset();
            AnimationUtils.lockedHotbarSlot = -1;
            AnimationUtils.wasEatAnimationPlaying = false;
            FirstPersonModEvents.onClientLogout();
        });
    }
}
