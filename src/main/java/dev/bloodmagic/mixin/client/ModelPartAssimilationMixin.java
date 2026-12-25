package dev.bloodmagic.mixin.client;

import dev.bloodmagic.client.render.BloodAssimilationRenderer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Morph-style per-part replacement. A mob's real cuboids are traversed with
 * their live bone transforms and emitted as separate flying blood-mass pieces.
 */
@Mixin(ModelPart.class)
public abstract class ModelPartAssimilationMixin {
    @Inject(
            method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void bloodmagic$renderAsAssimilatingFlesh(MatrixStack matrices, VertexConsumer vertices,
            int light, int overlay, int color, CallbackInfo ci) {
        if (BloodAssimilationRenderer.isActive()) {
            ci.cancel();
            BloodAssimilationRenderer.renderModelPart((ModelPart)(Object)this,
                    matrices, vertices, light, overlay);
        }
    }
}
