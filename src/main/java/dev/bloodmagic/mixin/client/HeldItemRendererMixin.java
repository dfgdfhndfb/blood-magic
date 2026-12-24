package dev.bloodmagic.mixin.client;

import dev.bloodmagic.registry.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a bespoke casting pose to the real first-person arm render.
 * The vanilla player hand is a single cuboid, so individual finger bones do not exist;
 * the accompanying client visual draws animated blood tendrils around the knuckles.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "renderArmHoldingItem", at = @At("HEAD"))
    private void bloodmagic$beginCastingPose(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider vertices,
                                             int light, float equipProgress, float swingProgress, Arm arm,
                                             CallbackInfo ci) {
        if (client.player == null || !client.player.isUsingItem()
                || !client.player.getActiveItem().isOf(ModItems.BLOOD_CONVERGENCE)) return;

        float progress = 1.0F - (float) client.player.getItemUseTimeLeft() / 36.0F;
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        float open = (float) Math.sin(progress * Math.PI);
        float side = arm == Arm.RIGHT ? 1.0F : -1.0F;

        matrices.push();
        // Hands peel away from the chest, rotate palm-inward, then tense before release.
        matrices.translate(side * (0.025F + open * 0.055F), -open * 0.025F, open * 0.045F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (5.0F + open * 17.0F)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-4.0F - open * 13.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (open * 9.0F)));
    }

    @Inject(method = "renderArmHoldingItem", at = @At("RETURN"))
    private void bloodmagic$endCastingPose(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider vertices,
                                           int light, float equipProgress, float swingProgress, Arm arm,
                                           CallbackInfo ci) {
        if (client.player != null && client.player.isUsingItem()
                && client.player.getActiveItem().isOf(ModItems.BLOOD_CONVERGENCE)) {
            matrices.pop();
        }
    }
}
