package io.github.memorytoame.immersiveeating.fabric.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.memorytoame.immersiveeating.fabric.Food;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 配置。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游用 NeoForge 的 {@code ModConfigSpec}：
 * <pre>
 *   ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
 *   builder.push("immersive_eating");
 *   ENABLE_RIGHT_BUTTON = builder.comment("...").define("enableRightClickAnimation", true);
 *   builder.pop();
 *   COMMON_SPEC = builder.build();
 *   // 注册：modContainer.registerConfig(ModConfig.Type.COMMON, COMMON_SPEC, "immersive_eating.toml");
 * </pre>
 *
 * <p>Fabric <b>没有内置配置系统</b>，所以改为直接读写 JSON
 * （Gson 是 Minecraft 自带的，不引入新依赖）。</p>
 *
 * <p>文件格式与上游不同（上游 TOML、本移植 JSON），但**键名保持一致**
 * （{@code immersive_eating.enableRightClickAnimation}），
 * 便于玩家从上游版本手工迁移。</p>
 *
 * <p>对外 API 与上游同形：{@code Config.ENABLE_RIGHT_BUTTON.get()}
 * → {@link #isEnableRightButton()}；另加
 * {@link #setEnableRightButton(boolean)} 供命令使用。</p>
 */
public final class Config {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "immersive_eating.json";
    private static final String SECTION = "immersive_eating";
    private static final String KEY_RIGHT_CLICK = "enableRightClickAnimation";

    /** 默认值 —— 与上游 {@code .define("enableRightClickAnimation", true)} 一致。 */
    private static boolean enableRightButton = true;

    private Config() {
    }

    public static boolean isEnableRightButton() {
        return enableRightButton;
    }

    public static void setEnableRightButton(boolean value) {
        enableRightButton = value;
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    /** 读取配置；文件不存在时写出默认值。 */
    public static void load() {
        Path path = configPath();
        if (!Files.exists(path)) {
            save();
            return;
        }
        try {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            JsonObject section = root.has(SECTION) && root.get(SECTION).isJsonObject()
                    ? root.getAsJsonObject(SECTION)
                    : root;
            if (section.has(KEY_RIGHT_CLICK)) {
                enableRightButton = section.get(KEY_RIGHT_CLICK).getAsBoolean();
            }
        } catch (IOException | RuntimeException e) {
            // 配置读坏了不能拖垮启动：记一条日志，用默认值继续。
            Food.LOGGER.warn("读取配置失败，使用默认值: {}", path, e);
        }
    }

    /** 写出配置。 */
    public static void save() {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            JsonObject section = new JsonObject();
            section.addProperty(KEY_RIGHT_CLICK, enableRightButton);
            JsonObject root = new JsonObject();
            root.add(SECTION, section);
            Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Food.LOGGER.warn("写出配置失败: {}", path, e);
        }
    }
}
