package io.github.memorytoame.immersiveeating.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.memorytoame.immersiveeating.fabric.Food;
import io.github.memorytoame.immersiveeating.fabric.additions.CustomRenderer;
import io.github.memorytoame.immersiveeating.fabric.additions.definiton.FoodDefinitionManager;
import io.github.memorytoame.immersiveeating.fabric.init.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.GeckoLibConstants;

import static io.github.memorytoame.immersiveeating.fabric.client.TransformationMatrixProperties.NORMAL;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {

    /** 诊断日志节流用（每 3 秒最多一条），避免逐帧刷屏。 */
    private static long LAST_DIAG_NANOS = 0L;

    @Inject(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V", at = @At("HEAD"), cancellable = true)
    private void renderStatic(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack poseStack, MultiBufferSource buffer, Level level, int light, int overlay, int seed, CallbackInfo ci){
        if (context != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.isUsingItem() && ItemStack.isSameItem(mc.player.getUseItem(), stack)) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return;
        }

        // ══════════ 诊断 ④：第一人称手持渲染的判定过程 ══════════
        // 只在"手持 kaleidoscope_cookery 物品"时打日志（节流到每 3 秒一条），
        // 平时不会刷屏。这一条能直接区分三种情况：
        //   · 完全没有这行      → mixin 没被调用（挂载点或 FIRST_PERSON_RIGHT_HAND 判定问题）
        //   · 有这行但 inList=false → 判定链断了（FoodDefinitionManager 列表为空/不含该物品）
        //   · 有这行且 inList=true  → 判定通过，问题在渲染或动画本身
        if (id.getNamespace().equals("kaleidoscope_cookery")) {
            long now = System.nanoTime();
            if (now - LAST_DIAG_NANOS > 3_000_000_000L) {
                LAST_DIAG_NANOS = now;
                boolean inIdList = FoodDefinitionManager.init_ItemIdList.contains(id.toString());
                boolean inItemList = FoodDefinitionManager.init_ItemList.contains(stack.getItem());
                io.github.memorytoame.immersiveeating.fabric.Food.LOGGER.info(
                        "[ImmersiveEating] 第一人称手持 {} | inIdList={} inItemList={} "
                                + "| 列表大小 idList={} itemList={} | useDuration={} isUsing={}",
                        id, inIdList, inItemList,
                        FoodDefinitionManager.init_ItemIdList.size(),
                        FoodDefinitionManager.init_ItemList.size(),
                        stack.getUseDuration(mc.player),
                        mc.player != null && mc.player.isUsingItem());
            }
        }

        if (FoodDefinitionManager.init_ItemIdList.contains(id.toString())){
            poseStack.pushPose();
            // Translate on X, Y, Z respectively.
            //xyz加 分别对应 右 上 后
            poseStack.translate(NORMAL.getTranslateX(), NORMAL.getTranslateY(), NORMAL.getTranslateZ());
            // poseStack.translate(debugX, debugY, debugZ);
            CustomRenderer customRenderer = CustomRenderer.rendererMap.get(id.getPath());
            if (customRenderer == null) {
                customRenderer = new CustomRenderer(id.toString());//id.toString 因为构造器里有一个解析path的方法
                CustomRenderer.rendererMap.put(id.getPath(), customRenderer);
            }
            ItemStack proxy = new ItemStack(ModItems.EMPTY.get());
            long instanceId = GeoItem.getId(stack);
            if (instanceId != Long.MAX_VALUE) {
                proxy.set(GeckoLibConstants.STACK_ANIMATABLE_ID_COMPONENT.get(), instanceId);
            }
            customRenderer.renderByItem(proxy, context, poseStack, buffer, light, overlay);
            poseStack.popPose();
            ci.cancel();
        }
    }
}
