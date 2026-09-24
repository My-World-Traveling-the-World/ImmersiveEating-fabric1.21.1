package io.github.memorytoame.immersiveeating.fabric.mixin;

import io.github.memorytoame.immersiveeating.fabric.client.CameraShake;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把进食镜头抖动施加到相机上。
 *
 * <h2>为什么需要这个 mixin</h2>
 * 上游（NeoForge）用 {@code ViewportEvent.ComputeCameraAngles} 事件直接改
 * yaw/pitch/roll。<b>Fabric 没有对应事件</b>（Fabric API 不提供相机角度钩子），
 * 所以改为在 {@code Camera.setup(...)} 的 TAIL 处直接改 {@code rotation} 四元数。
 *
 * <h2>实现要点</h2>
 * <ul>
 *   <li>1.21.1 的 {@code Camera} 只有 {@code setRotation(yaw, pitch)}
 *       与一个 {@code rotation} 四元数字段，<b>没有独立的 roll 通道</b>。</li>
 *   <li>yaw/pitch 用 {@code Mth.lerp} 插值后直接叠加到原角度上
 *       （等价于上游的 {@code event.setYaw(getYaw() + interpYaw)}）。</li>
 *   <li>roll 在 {@code setup} 之后绕**视线方向**（相机局部 +Z）旋转，
 *       视觉上等价于上游的 roll 偏移。</li>
 * </ul>
 *
 * <p>{@code require = 0}：上游的 {@code Camera.setup} 签名若变化，
 * 静默失效而不是崩游戏 —— 抖动是装饰性效果，不该拖垮渲染。</p>
 */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract org.joml.Quaternionf rotation();

    @Inject(method = "setup", at = @At("TAIL"), require = 0)
    private void food$applyShake(BlockGetter level, Entity entity, boolean detached,
                                 boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!CameraShake.isActive()) {
            return;
        }
        // 只改第一人称（与上游 onComputeCameraAngles 的判据一致）
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.options == null || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        float dy = CameraShake.interpYaw(partialTick);
        float dp = CameraShake.interpPitch(partialTick);
        float dr = CameraShake.interpRoll(partialTick);

        // 读当前朝向：从四元数反解 yaw/pitch，加上偏移后写回。
        org.joml.Vector3f euler = new org.joml.Vector3f();
        rotation().getEulerAnglesYXZ(euler);
        setRotation(euler.y + dy, euler.x + dp);

        // roll：绕相机视线轴（局部 +Z）旋转
        if (dr != 0.0F) {
            rotation().rotateZ((float) Math.toRadians(dr));
        }
    }
}
