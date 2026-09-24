package io.github.memorytoame.immersiveeating.fabric.init;

import io.github.memorytoame.immersiveeating.fabric.Food;
import io.github.memorytoame.immersiveeating.fabric.additions.Empty;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * 物品注册。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * <pre>
 * NeoForge                                        Fabric
 * ──────────────────────────────────────────────  ──────────────────────────────────────
 * DeferredRegister.createItems(MODID)             （无 —— 直接用 Registry.register）
 * ITEMS.register(eventBus)                        在 onInitialize() 里调 register()
 * ITEMS.registerItem(name, factory, props)        Registry.register(BuiltInRegistries.ITEM,
 *                                                     id, new Empty(props))
 * </pre>
 *
 * <p>上游用 {@code Supplier<Empty>} 延迟取值（NeoForge 的注册发生在构造器之后）。
 * Fabric 的 {@code Registry.register} 会**立即返回实例**，所以这里直接存实例；
 * 为减小对调用方的改动，仍用 {@link Supplier} 包装，
 * {@code ModItems.EMPTY.get()} 的写法保持不变。</p>
 */
public class ModItems {

    /**
     * "empty" 占位物品。
     *
     * <p>它是整个 mod 的核心：吃饭动画都挂在它身上（GeckoLib 的
     * {@code GeoItem}），第一人称渲染时用它做代理 stack。</p>
     */
    public static final Supplier<Empty> EMPTY = createEmpty();

    private static Supplier<Empty> createEmpty() {
        Empty item = new Empty(new Item.Properties());
        Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Food.MODID, "empty"),
                item);
        return () -> item;
    }

    /**
     * 由 {@code Food.onInitialize()} 调用。
     *
     * <p>实际注册已由 {@link #EMPTY} 的静态初始化完成，
     * 这里只是保留上游 {@code ModItems.register(eventBus)} 的调用形状，
     * 并**确保类被加载**（否则静态字段不会触发）。</p>
     */
    public static void register() {
        // 触发类初始化
        Supplier<Empty> ignored = EMPTY;
    }
}
