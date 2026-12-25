package dev.bloodmagic.mixin.client;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * During the final assimilation phase the vanilla mob model is replaced by
 * the custom red flesh fragments rendered by BloodVascularTetherRenderer.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void bloodmagic$replaceVictimWithFlesh(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        if (BloodMagicClient.isBloodGraspTarget(entity)) {
            ci.cancel();
        }
    }
}
