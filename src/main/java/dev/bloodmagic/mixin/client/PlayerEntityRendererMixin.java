package dev.bloodmagic.mixin.client;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Removes only the local player's ordinary arm meshes while Blood Magic's
 * tentacle form is active. The world-space fleshy limbs replace them.
 */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void bloodmagic$replaceArmsWithTentacles(AbstractClientPlayerEntity player, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !client.player.getUuid().equals(player.getUuid())
                || !BloodMagicClient.isTentacleFormActive()) {
            return;
        }

        PlayerEntityModel<?> model = ((PlayerEntityRenderer)(Object)this).getModel();
        model.leftArm.visible = false;
        model.rightArm.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
    }
}
