package io.github.memorytoame.immersiveeating.fabric.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import io.github.memorytoame.immersiveeating.fabric.config.Config;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /immeat config enableRightClickAnimation <true|false>} 命令。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * <ul>
 *   <li>{@code &#64;EventBusSubscriber} + {@code RegisterCommandsEvent}
 *       → {@link CommandRegistrationCallback#EVENT}</li>
 *   <li>{@code event.getDispatcher()} → 回调直接给的 {@code dispatcher} 参数</li>
 *   <li>{@code Config.COMMON_SPEC.save()} →
 *       {@code Config.save()}（本移植自行读写 JSON，见 Config 类）</li>
 * </ul>
 */
public class CommandEvents {

    /**
     * 幂等保护。
     *
     * <p>{@code CommandRegistrationCallback.EVENT} 是**全局事件**：
     * 对同一个事件反复 {@code register} 会把监听器越堆越多
     * （进出几次世界后同一条命令被注册多遍）。
     * 这里加一道闸，无论调用多少次都只真正注册一次。</p>
     */
    private static boolean registered = false;

    private CommandEvents() {
    }

    /**
     * 注册命令。由 {@code ClientSetup.onInitializeClient()} 调用一次。
     *
     * <p>本方法<b>幂等</b>：重复调用不会重复注册。</p>
     */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(
                        Commands.literal("immeat")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("config")
                                        .then(Commands.literal("enableRightClickAnimation")
                                                .then(Commands.argument("value", BoolArgumentType.bool())
                                                        .executes(context -> {
                                                            boolean enabled = BoolArgumentType.getBool(context, "value");
                                                            Config.setEnableRightButton(enabled);
                                                            Config.save();
                                                            context.getSource().sendSuccess(
                                                                    () -> Component.literal("enableRightClickAnimation = " + enabled),
                                                                    true);
                                                            return 1;
                                                        })
                                                )
                                        )
                                )
                )
        );
    }
}
