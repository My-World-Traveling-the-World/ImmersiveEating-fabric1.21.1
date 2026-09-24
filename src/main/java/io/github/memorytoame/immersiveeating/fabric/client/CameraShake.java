package io.github.memorytoame.immersiveeating.fabric.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 进食时的镜头抖动。
 *
 * <h2>移植说明（NeoForge → Fabric）</h2>
 * 上游用两个 NeoForge 事件：
 * <ul>
 *   <li>{@code ClientTickEvent.Post} → 由 {@code ClientSetup} 在
 *       {@code ClientTickEvents.END_CLIENT_TICK} 里调 {@link #onClientTick()}</li>
 *   <li>{@code ViewportEvent.ComputeCameraAngles} → <b>Fabric 无对应事件</b>。
 *       改由 {@code CameraMixin} 在 {@code Camera.setup(...)} 之后
 *       调 {@link #applyToCamera(float)}，把抖动量写进相机旋转。</li>
 * </ul>
 *
 * <p>注意上游在 {@code ComputeCameraAngles} 里是**加**到已有 yaw/pitch/roll 上；
 * 1.21.1 的 {@code Camera} 只有 {@code setRotation(yaw, pitch)} 与一个
 * {@code rotation} 四元数，没有独立的 roll 通道，所以本移植：
 * yaw/pitch 直接相加；roll 通过绕视线轴的四元数叠加实现（等效于上游的 roll）。</p>
 */
public final class CameraShake {

    private static float yaw;
    private static float pitch;
    private static float roll;

    private static float yawVel;
    private static float pitchVel;
    private static float rollVel;

    private static float prevYaw;
    private static float prevPitch;
    private static float prevRoll;

    private CameraShake() {
    }

    public static void trigger() {
        ThreadLocalRandom random = ThreadLocalRandom.current();

        float pitchStrength = random.nextFloat(3.2F, 4.0F);
        float yawStrength = random.nextFloat(0.2F, 0.6F);
        float rollStrength = random.nextFloat(1.5F, 2.1F);

        pitchVel += random.nextBoolean() ? pitchStrength : -pitchStrength;
        yawVel += random.nextBoolean() ? yawStrength : -yawStrength;
        rollVel += random.nextBoolean() ? rollStrength : -rollStrength;
    }

    /**
     * 每条客户端 tick 调用一次。
     *
     * <p>除弹簧积分外，还顺带驱动 {@link HeldItemMotion} 的三段惯性
     * —— 上游把它们都挂在同一个 tick 处理器里。</p>
     */
    public static void onClientTick() {
        tick();
        HeldItemMotion.tickInertia();
        HeldItemMotion.tickJump();
        HeldItemMotion.tickCrouch();
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reset();
            return;
        }
        prevYaw = yaw;
        prevPitch = pitch;
        prevRoll = roll;

        yawVel += -yaw * 0.25F;
        yawVel *= 0.68F;
        yaw += yawVel;

        pitchVel += -pitch * 0.25F;
        pitchVel *= 0.68F;
        pitch += pitchVel;

        rollVel += -roll * 0.25F;
        rollVel *= 0.68F;
        roll += rollVel;

        yaw = Mth.clamp(yaw, -2.0F, 2.0F);
        pitch = Mth.clamp(pitch, -4.0F, 4.0F);
        roll = Mth.clamp(roll, -2.0F, 2.0F);
    }

    /** 插值后的当前偏移量，供 {@code CameraMixin} 取用。 */
    public static float interpYaw(float partialTick) {
        return Mth.lerp(partialTick, prevYaw, yaw);
    }

    public static float interpPitch(float partialTick) {
        return Mth.lerp(partialTick, prevPitch, pitch);
    }

    public static float interpRoll(float partialTick) {
        return Mth.lerp(partialTick, prevRoll, roll);
    }

    /** 当前是否有实际偏移（全为 0 时相机 mixin 可以跳过，省一次矩阵运算）。 */
    public static boolean isActive() {
        return yaw != 0.0F || pitch != 0.0F || roll != 0.0F
                || yawVel != 0.0F || pitchVel != 0.0F || rollVel != 0.0F;
    }

    public static void reset() {
        yaw = 0.0F;
        pitch = 0.0F;
        roll = 0.0F;

        yawVel = 0.0F;
        pitchVel = 0.0F;
        rollVel = 0.0F;

        prevYaw = 0.0F;
        prevPitch = 0.0F;
        prevRoll = 0.0F;
    }
}
