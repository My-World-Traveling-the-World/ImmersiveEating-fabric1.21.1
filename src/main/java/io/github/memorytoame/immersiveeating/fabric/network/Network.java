package io.github.memorytoame.immersiveeating.fabric.network;

import io.github.memorytoame.immersiveeating.fabric.network.packet.AnimationPacket;
import io.github.memorytoame.immersiveeating.fabric.network.packet.CustomUsingPacket;
import io.github.memorytoame.immersiveeating.fabric.network.packet.FinishUsePacket;
import io.github.memorytoame.immersiveeating.fabric.network.packet.SoundPacket;
import io.github.memorytoame.immersiveeating.fabric.network.packet.StopAnimationPacket;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * 网络负载注册。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * <pre>
 * NeoForge                                       Fabric
 * ───────────────────────────────────────────    ──────────────────────────────────────────
 * &#64;SubscribeEvent RegisterPayloadHandlersEvent     （无事件 —— 直接静态注册）
 * event.registrar("1")                           不需要协议版本号
 * registrar.playToServer(TYPE, CODEC, handler)   PayloadTypeRegistry.playC2S().register(TYPE, CODEC)
 *                                                + ServerPlayNetworking.registerGlobalReceiver(...)
 * </pre>
 *
 * <p>上游 5 个包**全部是 playToServer**（客户端 → 服务端），没有 S2C，
 * 所以这里只注册 C2S。</p>
 *
 * <p>上游 {@code PayloadRegistrar} 带一个协议版本 "1"；Fabric 没有这个概念
 * （协议不匹配靠 mod 版本校验），忽略即可。</p>
 */
public final class Network {

    private Network() {
    }

    public static void register() {
        // ── 注册负载类型（客户端 → 服务端）──
        PayloadTypeRegistry.playC2S().register(AnimationPacket.TYPE, AnimationPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(SoundPacket.TYPE, SoundPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(FinishUsePacket.TYPE, FinishUsePacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(CustomUsingPacket.TYPE, CustomUsingPacket.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(StopAnimationPacket.TYPE, StopAnimationPacket.STREAM_CODEC);

        // ── 绑定服务端接收器 ──
        // 上游把 handler 直接交给 registrar；Fabric 要在这里显式绑定。
        // 注意：Fabric 的接收器回调**已经在服务端主线程**上执行，
        // 所以不需要上游那层 context.enqueueWork(...)。
        ServerPlayNetworking.registerGlobalReceiver(AnimationPacket.TYPE,
                (payload, context) -> AnimationPacket.handle(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(SoundPacket.TYPE,
                (payload, context) -> SoundPacket.handle(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(FinishUsePacket.TYPE,
                (payload, context) -> FinishUsePacket.handle(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(CustomUsingPacket.TYPE,
                (payload, context) -> CustomUsingPacket.handle(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(StopAnimationPacket.TYPE,
                (payload, context) -> StopAnimationPacket.handle(payload, context.player()));
    }
}
