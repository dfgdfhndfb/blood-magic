package dev.bloodmagic.mixin.client;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.item.BloodAbilityState;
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
 * Animate the vanilla bare hands while the player charges a blood ability.
 * No held item is required or rendered as the ability focus.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void bloodmagic$startConvergenceMotion(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (!item.isEmpty() || !BloodMagicClient.isChargingAbility()) return;
        float charge = Math.max(0.0F, Math.min(1.0F, BloodMagicClient.getAbilityChargeTicks() / 36.0F));
        float pulse = (float)Math.sin(player.age * 0.32F);
        float side = hand == Hand.MAIN_HAND ? 1.0F : -1.0F;
        float spread = (float)Math.sin(charge * Math.PI * 0.72F);
        matrices.push();
        if (BloodMagicClient.getSelectedAbility() == BloodAbilityState.MODE_THRALL) {
            // Spread both arms, hold the blood core between them, then draw wrists inward for the slam.
            matrices.translate(side * (0.045F + spread * 0.22F), -0.025F - spread * 0.055F,
                    -0.035F - charge * 0.075F);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (12.0F + spread * 34.0F)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8.0F - spread * 30.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (9.0F + spread * 18.0F)));
            return;
        }
        // Open outward, rotate palm toward the other hand, then pull both hands inward to compress blood.
        matrices.translate(side * (0.035F + spread * 0.105F), -0.025F - spread * 0.035F,
                -0.035F + pulse * 0.012F - charge * 0.035F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (7.0F + spread * 24.0F)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-7.0F - spread * 20.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (9.0F + spread * 16.0F)));
        matrices.scale(1.0F + charge * 0.08F, 1.0F + charge * 0.08F, 1.0F + charge * 0.08F);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void bloodmagic$startGraspPose(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (!item.isEmpty() || !BloodMagicClient.isBloodGrasping()) return;
        float side = hand == Hand.MAIN_HAND ? 1.0F : -1.0F;
        float pulse = (float)Math.sin(player.age * 0.24F);
        matrices.push();
        // The palm reaches forward and turns inward as if pulling a taut blood thread.
        matrices.translate(side * 0.045F, -0.045F + pulse * 0.008F, -0.12F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 17.0F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-24.0F + pulse * 2.5F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 13.0F));
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void bloodmagic$startSummonImpact(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (!item.isEmpty() || !BloodMagicClient.isSummonImpactAnimation()) return;
        float side = hand == Hand.MAIN_HAND ? 1.0F : -1.0F;
        float progress = BloodMagicClient.getSummonImpactProgress();
        float slam = (float)Math.sin(progress * Math.PI);
        matrices.push();
        matrices.translate(side * (0.13F - progress * 0.10F), -0.10F - slam * 0.12F,
                -0.08F - slam * 0.18F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (32.0F - progress * 58.0F)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-14.0F - slam * 45.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 18.0F));
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void bloodmagic$hideTransformedHand(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (item.isEmpty() && BloodMagicClient.isTentacleFormActive()) ci.cancel();
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void bloodmagic$finishConvergenceMotion(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (item.isEmpty() && BloodMagicClient.isChargingAbility()) matrices.pop();
        if (item.isEmpty() && BloodMagicClient.isBloodGrasping()) matrices.pop();
        if (item.isEmpty() && BloodMagicClient.isSummonImpactAnimation()) matrices.pop();
    }
}