package dev.bloodmagic.mixin.client;

import dev.bloodmagic.client.render.BloodAssimilationRenderer;
import dev.bloodmagic.client.render.BloodGrappleDeformationRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Opens scoped captures while a living entity is rendered. Assimilation can
 * replace the target's cuboids; grapple pressure deforms its live model bones.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void bloodmagic$beginAssimilation(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        BloodAssimilationRenderer.begin(entity, tickDelta, vertices, light);
        BloodGrappleDeformationRenderer.begin(entity);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void bloodmagic$endAssimilation(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        BloodGrappleDeformationRenderer.end();
        BloodAssimilationRenderer.end(entity);
    }
}
