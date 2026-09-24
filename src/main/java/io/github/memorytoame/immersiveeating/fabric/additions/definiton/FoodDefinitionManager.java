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
        list.clear();
        soundMappings.clear();
        invisibleMappings.clear();
        init_ItemList.clear();
        init_ItemIdList.clear();
        for (Map.Entry<ResourceLocation, JsonElement> entry : pObject.entrySet()) {
            FoodDefinition definition = GSON.fromJson(entry.getValue(), FoodDefinition.class);
            list.add(definition);
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(definition.getItem()));
            if (item != null) {
                init_ItemIdList.add(definition.getItem());
                init_ItemList.add(item);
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
