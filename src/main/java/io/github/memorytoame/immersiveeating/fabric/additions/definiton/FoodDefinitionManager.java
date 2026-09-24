package io.github.memorytoame.immersiveeating.fabric.additions.definiton;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import io.github.memorytoame.immersiveeating.fabric.Food;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.*;

/**
 * 食物定义加载器（读 {@code assets/food/definitions/*.json}）。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游只需继承 {@code SimpleJsonResourceReloadListener}，通过
 * {@code RegisterClientReloadListenersEvent} 注册。
 *
 * <p><b>Fabric 额外要求</b>：{@code ResourceManagerHelper.registerReloadListener}
 * 收的是 {@link IdentifiableResourceReloadListener}，所以这里要多实现一个
 * {@link #getFabricId()}。少了它编译报
 * 「不兼容的类型: FoodDefinitionManager无法转换为IdentifiableResourceReloadListener」。</p>
 *
 * <p>ID 必须全局唯一，用 mod id + 用途命名。</p>
 */
public class FoodDefinitionManager extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {


    private static final Gson GSON = new Gson();

    public FoodDefinitionManager() {
        super(GSON, "definitions");
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(Food.MODID, "food_definitions");
    }

    public static final List<FoodDefinition> list = new ArrayList();
    public static final List<String> init_ItemIdList = new ArrayList<>();
    public static final List<Item> init_ItemList = new ArrayList<>();
    private static final Map<String, Map<String, String>> soundMappings = new HashMap<>();
    private static final Map<String, Set<String>> invisibleMappings = new HashMap<>();

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> pObject, ResourceManager pResourceManager, ProfilerFiller pProfiler) {
        // ══════════ 诊断 ①：监听器到底有没有被调用 ══════════
        // 若日志里【完全没有】这一行，说明 apply 压根没跑
        // （监听器没注册 / 资源路径不对），那是另一类根因。
        // 若这行出现但 count=0，说明路径对了但没读到文件。
        Food.LOGGER.info("[ImmersiveEating] FoodDefinitionManager.apply 被调用，读到 {} 个定义文件",
                pObject.size());

        list.clear();
        soundMappings.clear();
        invisibleMappings.clear();
        init_ItemList.clear();
        init_ItemIdList.clear();
        int invalid = 0;
        for (Map.Entry<ResourceLocation, JsonElement> entry : pObject.entrySet()) {
            FoodDefinition definition = GSON.fromJson(entry.getValue(), FoodDefinition.class);
            list.add(definition);
            ResourceLocation itemId = ResourceLocation.parse(definition.getItem());
            Item item = BuiltInRegistries.ITEM.get(itemId);

            // ── 移植加固：不能只判 null ──
            //
            // 上游写的是 `if (item != null)`，但在 1.21.1 上**这个判断恒为真**：
            // BuiltInRegistries.ITEM 是 DefaultedRegistry，对未知 id
            // **返回 Items.AIR 而不是 null**。
            //
            // 于是任何解析不到的 id 都会以 AIR 的身份混进 init_ItemList，
            // 而消费侧全是 `init_ItemList.contains(stack.getItem())`
            // （GameplayEvents / InputEvents / PunchyConfigMixin）——
            // **空手时 getItem() 就是 Items.AIR** ⇒ 空手右键 / 按 U
            // 也会触发吃饭动画。
            //
            // 实测：本 mod 自带 18 个定义在 kaleidoscope_cookery 1.4.1.1 里
            // 全部存在，所以当前不会触发；但玩家换 Kaleidoscope 版本、
            // 或未装 Kaledoscope 时（定义全部解析失败）就会中招。
            // 用 getOptional + AIR 双重排除彻底堵住。
            boolean valid = BuiltInRegistries.ITEM.getOptional(itemId).isPresent()
                    && item != Items.AIR;
            if (valid) {
                init_ItemIdList.add(definition.getItem());
                init_ItemList.add(item);
            } else {
                invalid++;
                Food.LOGGER.warn("[ImmersiveEating] 定义里的物品不存在，已跳过: {} (parsed={})",
                        definition.getItem(), itemId);
            }

            if (definition.getSounds() != null) {
                soundMappings.computeIfAbsent(definition.getItem(), ignored -> new HashMap<>()).putAll(definition.getSounds());
            }
            if (definition.getInvisible() != null && !definition.getInvisible().isEmpty()) {
                Set<String> invisibleBones = invisibleMappings.computeIfAbsent(definition.getItem(), ignored -> new HashSet<>());
                for (String boneName : definition.getInvisible()) {
                    if (boneName != null && !boneName.isBlank()) {
                        invisibleBones.add(boneName.toLowerCase());
                    }
                }
            }
        }

        // ══════════ 诊断 ②：解析结果汇总 ══════════
        // 这是判断"判定链是否就绪"的关键一行：
        //   · 有效 18  → 列表正常，问题在渲染/mixin 侧
        //   · 有效 0   → 物品查找全失败（注册表时机或 Kaleidoscope 未加载）
        Food.LOGGER.info("[ImmersiveEating] 定义解析完成: 文件 {} 个, 解析异常 {} 个, 物品有效 {} 个"
                        + "  → init_ItemList.size()={}",
                pObject.size(), invalid, init_ItemList.size(), init_ItemList.size());
    }

    public static ResourceLocation getSound(String itemId, String keyframeName) {
        Map<String, String> itemSounds = soundMappings.get(itemId);
        if (itemSounds == null) {
            return null;
        }
        String soundId = itemSounds.get(keyframeName);
        return soundId == null || soundId.isBlank() ? null : ResourceLocation.tryParse(soundId);
    }

    public static boolean isInvisible(String itemId, String boneName) {
        Set<String> invisibleBones = invisibleMappings.get(itemId);
        return invisibleBones != null && boneName != null && invisibleBones.contains(boneName.toLowerCase());
    }
}
