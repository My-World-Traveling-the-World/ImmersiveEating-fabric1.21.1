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
     * 注册命令。
     *
     * <p>从 {@code ClientSetup} 的 JOIN 回调里调用 —— 每次进入世界注册一次，
     * 与 Fabric 的 {@code CommandRegistrationCallback} 语义一致
     * （它在服务端 dispatcher 重建时触发）。</p>
     */
    public static void register() {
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
