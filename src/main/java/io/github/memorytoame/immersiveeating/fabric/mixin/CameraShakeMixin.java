package io.github.memorytoame.immersiveeating.fabric.mixin;

import io.github.memorytoame.immersiveeating.fabric.client.CameraShake;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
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
 * yaw/pitch/roll。<b>Fabric 没有对应事件</b>，所以改为在
 * {@code Camera.setup(...)} 的 TAIL 处直接改相机旋转。
 *
 * <h2>⚠️ 曾经踩过的坑：单位</h2>
 * 第一版实现是「从 {@code rotation} 四元数反解出 euler，再加偏移写回」，
 * 结果**视角完全转不动、前进变成斜着走**。原因是**单位不一致**：
 *
 * <pre>
 *   Camera.setRotation(yaw, pitch)   ← 收【度】
 *       ↓ 内部实现
 *   rotation.rotationYXZ(π - yRot * 0.017453292f, -xRot * 0.017453292f, 0)
 *                            ^^^^^^^^^^^^^ 这是度→弧度的换算
 *
 *   Quaternionf.getEulerAnglesYXZ(v) ← 返回【弧度】
 * </pre>
 *
 * 把弧度值（≈±1.57）当成度喂给 {@code setRotation}，相机就被拉回到接近 0°
 * —— 表现为"视角锁死"。而玩家的**移动方向**是按玩家自己的 yaw 算的，
 * 相机朝向与之一致，但由于相机被锁死，视觉上就变成"前进斜着走"。
 *
 * <b>修法</b>：直接用 {@code getYRot()}/{@code getXRot()}（它们返回的就是度，
 * 与 {@code setRotation} 同一单位），不要经过四元数。
 *
 * <h2>roll 的处理</h2>
 * 1.21.1 的 {@code Camera} 只有 {@code setRotation(yaw, pitch)}，
 * <b>没有独立的 roll 通道</b>（上游的 {@code ComputeCameraAngles} 有 {@code setRoll}）。
 * 这里通过绕相机局部 +Z 轴旋转 {@code rotation} 四元数来等效实现，
 * 并且是**在 setRotation 重建四元数之后**再叠加，顺序不能反。
 */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Shadow
    public abstract org.joml.Quaternionf rotation();

    @Inject(method = "setup", at = @At("TAIL"), require = 0)
    private void food$applyShake(BlockGetter level, Entity entity, boolean detached,
                                 boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!CameraShake.isActive()) {
            return;
        }
        // 只改第一人称（与上游 onComputeCameraAngles 的判据一致）
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        float dy = CameraShake.interpYaw(partialTick);
        float dp = CameraShake.interpPitch(partialTick);
        float dr = CameraShake.interpRoll(partialTick);

        // ★ 单位必须是【度】—— getYRot()/getXRot() 返回的就是度，
        //   与 setRotation 一致。绝不能拿四元数反解的弧度值。
        setRotation(getYRot() + dy, getXRot() + dp);

        // roll：setRotation 已重建过 rotation 四元数，这里在其基础上
        // 绕相机视线轴（局部 +Z）叠加。视觉上等价于上游的 roll 偏移。
        if (dr != 0.0F) {
            rotation().rotateZ((float) Math.toRadians(dr));
        }
    }
}
