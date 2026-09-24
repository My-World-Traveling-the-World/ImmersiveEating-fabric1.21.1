package io.github.memorytoame.immersiveeating.fabric.client.key;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * 按键绑定。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游的构造器带一个 {@code KeyConflictContext.IN_GAME}
 * （NeoForge 专有，用于限定"仅在游戏内生效"）：
 * <pre>
 *   new KeyMapping("key.food.animation",
 *                  KeyConflictContext.IN_GAME,      // ← NeoForge 专有参数
 *                  InputConstants.Type.KEYSYM,
 *                  GLFW.GLFW_KEY_U,
 *                  "key.categories.food");
 * </pre>
 *
 * <p>1.21.1 的 {@code KeyMapping} 构造器<b>没有</b>这个参数，
 * 所以直接去掉。副作用是按键在 GUI 里也会响应，但上游实际也只用了
 * {@code consumeClick()}，且 {@code InputEvents} 里已判断 {@code mc.screen}，
 * 行为一致。</p>
 */
public class ModKeyMappings {

    public static final KeyMapping ANIMATION = new KeyMapping(
            "key.food.animation",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_U,
            "key.categories.food"
    );
}
