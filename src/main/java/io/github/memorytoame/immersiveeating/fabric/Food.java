package io.github.memorytoame.immersiveeating.fabric;

import io.github.memorytoame.immersiveeating.fabric.config.Config;
import io.github.memorytoame.immersiveeating.fabric.init.ModItems;
import io.github.memorytoame.immersiveeating.fabric.network.Network;
import io.github.memorytoame.immersiveeating.fabric.unique.UniqueItem;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * mod 主入口。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游（NeoForge）：
 * <pre>
 *   &#64;Mod(Food.MODID)
 *   public Food(IEventBus modEventBus, ModContainer modContainer) {
 *       modEventBus.addListener(Network::register);      // 注册网络负载
 *       ModItems.register(modEventBus);                  // 注册物品
 *       UniqueItem.initUniqueItemMap();
 *       modContainer.registerConfig(ModConfig.Type.COMMON, Config.COMMON_SPEC, "...");
 *   }
 * </pre>
 *
 * Fabric 的等价物：
 * <ul>
 *   <li>{@code @Mod} + 构造器注入 → 实现 {@link ModInitializer#onInitialize()}</li>
 *   <li>{@code modEventBus.addListener(Network::register)} →
 *       直接在 {@code onInitialize()} 里调 {@code Network.register()}
 *       （Fabric 的 {@code PayloadTypeRegistry} 是静态注册表，不需要事件总线）</li>
 *   <li>{@code ModItems.register(eventBus)} →
 *       {@code ModItems.register()}（Fabric 用 {@code Registry.register} 直接注册）</li>
 *   <li>{@code registerConfig(ModConfig.Type.COMMON, ...)} →
 *       {@code Config.load()}（Fabric 无内置配置系统，自行读写 JSON）</li>
 * </ul>
 */
public class Food implements ModInitializer {

    /**
     * ★ 保持 "food" 不变。
     *
     * 上游的数据包、语言键、资源路径、以及 PunchyConfigMixin 里的
     * 物品判定全都基于这个命名空间；改掉会让所有自带资源失效。
     */
    public static final String MODID = "food";
    public static final String AUTHOR = "XianYue";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);
    public static boolean DEBUG = false;

    @Override
    public void onInitialize() {
        Network.register();
        ModItems.register();
        UniqueItem.initUniqueItemMap();
        Config.load();
    }
}
