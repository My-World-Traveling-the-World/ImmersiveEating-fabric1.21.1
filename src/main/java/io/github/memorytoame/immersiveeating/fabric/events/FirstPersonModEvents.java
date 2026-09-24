package io.github.memorytoame.immersiveeating.fabric.events;

import io.github.memorytoame.immersiveeating.fabric.additions.definiton.FoodDefinitionManager;
import io.github.memorytoame.immersiveeating.fabric.mixin.Accessor.ItemInHandRendererAccessor;
import io.github.memorytoame.immersiveeating.fabric.utils.AnimationUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;

/**
 * FirstPersonMod（第一人称模型）共存处理。
 *
 * <h2>为什么需要它</h2>
 * FirstPersonMod 会接管第一人称手臂渲染。吃自定义食物时两者会打架
 * （拿食物的手被 FirstPersonMod 覆盖成空手），所以本 mod 在"手持自定义食物
 * 且俯仰角不大"时，**临时把 FirstPersonMod 关掉**，回到原版手臂渲染，
 * 吃完再恢复它原来的开关状态。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * <ul>
 *   <li>{@code &#64;EventBusSubscriber} + {@code ClientTickEvent.Post}
 *       → 由 {@code ClientSetup} 在 {@code ClientTickEvents.END_CLIENT_TICK}
 *         里调 {@link #onClientTick(Minecraft)}</li>
 *   <li>{@code ClientPlayerNetworkEvent.LoggingOut}
 *       → {@code ClientPlayConnectionEvents.DISCONNECT} → {@link #onClientLogout()}</li>
 *   <li>{@code ModList.get().isLoaded("firstperson")}
 *       → {@code FabricLoader.getInstance().isModLoaded("firstperson")}</li>
 * </ul>
 *
 * <p>FirstPersonMod 未安装时 {@code isModLoaded} 返回 false，
 * {@code findApi()} 直接返回，整段逻辑不执行 —— 与上游一致。
 * <b>我们整合包当前未装这个 mod</b>，所以这条路径实际不会触发。</p>
 */
public final class FirstPersonModEvents {

    private static final float VANILLA_PITCH_MAX = 60.0F;
    private static final Logger LOGGER = LoggerFactory.getLogger("food/firstperson");
    private static boolean lookupDone;
    private static boolean forcedVanilla;
    private static boolean previousEnabled;
    private static Method isEnabledMethod;
    private static Method setEnabledMethod;

    private FirstPersonModEvents() {
    }

    public static void onClientTick(Minecraft mc) {
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
            restorePreviousState();
            return;
        }
        if (!findApi()) {
            return;
        }
        if (AnimationUtils.isAnimationLocked()) {
            forceVanillaFirstPerson(mc);
            return;
        }
        if (mc.player.getXRot() <= VANILLA_PITCH_MAX
                && FoodDefinitionManager.init_ItemList.contains(mc.player.getMainHandItem().getItem())) {
            forceVanillaFirstPerson(mc);
        } else {
            restorePreviousState();
        }
    }

    public static void onClientLogout() {
        restorePreviousState();
    }

    private static void forceVanillaFirstPerson(Minecraft minecraft) {
        if (!forcedVanilla) {
            previousEnabled = isFirstPersonModEnabled();
            forcedVanilla = true;
            if (previousEnabled) {
                playVanillaReequipAnimation(minecraft);
            }
        }
        setFirstPersonModEnabled(false);
    }

    private static boolean findApi() {
        if (lookupDone) {
            return isEnabledMethod != null && setEnabledMethod != null;
        }
        lookupDone = true;
        if (!FabricLoader.getInstance().isModLoaded("firstperson")) {
            return false;
        }
        try {
            Class<?> api = Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI", false,
                    FirstPersonModEvents.class.getClassLoader());
            isEnabledMethod = api.getMethod("isEnabled");
            setEnabledMethod = api.getMethod("setEnabled", boolean.class);
            return true;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.warn("FirstPersonMod API was not found.", exception);
            return false;
        }
    }

    private static boolean isFirstPersonModEnabled() {
        try {
            return (boolean) isEnabledMethod.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.warn("Could not read FirstPersonMod state.", exception);
            return false;
        }
    }

    private static void setFirstPersonModEnabled(boolean enabled) {
        try {
            setEnabledMethod.invoke(null, enabled);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.warn("Could not change FirstPersonMod state.", exception);
        }
    }

    private static void playVanillaReequipAnimation(Minecraft minecraft) {
        ItemStack stack = minecraft.player.getMainHandItem();
        if (stack.isEmpty()) {
            return;
        }
        ItemInHandRendererAccessor itemInHandRenderer =
                (ItemInHandRendererAccessor) minecraft.gameRenderer.itemInHandRenderer;
        ItemStack fakeStack = stack.copy();
        fakeStack.setCount(stack.getCount() + 1);
        itemInHandRenderer.setMainHandItem(fakeStack);
    }

    private static void restorePreviousState() {
        if (!forcedVanilla || !findApi()) {
            forcedVanilla = false;
            return;
        }
        setFirstPersonModEnabled(previousEnabled);
        forcedVanilla = false;
    }
}
