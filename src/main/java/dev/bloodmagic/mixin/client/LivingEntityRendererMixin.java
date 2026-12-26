package dev.bloodmagic.mixin.client;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.client.render.BloodAssimilationRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Opens a scoped capture while the selected mob is rendered. Individual
 * ModelParts are replaced in-place by BloodAssimilationRenderer, so the
 * target can never disappear before its replacement geometry is submitted.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void bloodmagic$beginAssimilation(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        // Open a scope for every living entity. Non-target entities explicitly
        // suspend the victim capture while nested renderers/layers are invoked.
        BloodAssimilationRenderer.begin(entity, tickDelta, vertices, light);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void bloodmagic$endAssimilation(LivingEntity entity, float yaw, float tickDelta,
            MatrixStack matrices, VertexConsumerProvider vertices, int light, CallbackInfo ci) {
        BloodAssimilationRenderer.end(entity);
    }
}
