package dev.bloodmagic.mixin.client;

import dev.bloodmagic.registry.ModItems;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The BOW use-action bypasses renderArmHoldingItem. Animate the complete first-person
 * casting hand/item branch instead, so the pose is actually applied while charging.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void bloodmagic$startConvergenceMotion(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (!item.isOf(ModItems.BLOOD_CONVERGENCE) || !player.isUsingItem()) return;
        float charge = Math.max(0.0F, Math.min(1.0F, 1.0F - player.getItemUseTimeLeft() / 36.0F));
        float pulse = (float)Math.sin(player.age * 0.32F);
        float side = hand == Hand.MAIN_HAND ? 1.0F : -1.0F;
        float spread = (float)Math.sin(charge * Math.PI * 0.72F);
        matrices.push();
        // Open outward, rotate palm toward the other hand, then pull both hands inward to compress blood.
        matrices.translate(side * (0.035F + spread * 0.105F), -0.025F - spread * 0.035F,
                -0.035F + pulse * 0.012F - charge * 0.035F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (7.0F + spread * 24.0F)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-7.0F - spread * 20.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (9.0F + spread * 16.0F)));
        matrices.scale(1.0F + charge * 0.08F, 1.0F + charge * 0.08F, 1.0F + charge * 0.08F);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void bloodmagic$finishConvergenceMotion(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (item.isOf(ModItems.BLOOD_CONVERGENCE) && player.isUsingItem()) matrices.pop();
    }
}