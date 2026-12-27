package dev.bloodmagic.mixin.client;

import dev.bloodmagic.engine.core.BloodMagicRuntime;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies a restrained render-only impulse; never changes player rotation or server physics. */
@Mixin(Camera.class)
public abstract class CameraCombatFeedbackMixin {
    @Shadow public abstract void setRotation(float yaw, float pitch);
    @Shadow public abstract float getYaw();
    @Shadow public abstract float getPitch();

    @Inject(method = "update", at = @At("TAIL"))
    private void bloodmagic$applyCombatFeedback(BlockView area, Entity focusedEntity,
            boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        float intensity = BloodMagicRuntime.getInstance().getCombat().getCameraShakeIntensity();
        float zoom = BloodMagicRuntime.getInstance().getCombat().getExecutionZoomProgress();
        if (intensity <= 0.001F && zoom <= 0.001F) return;
        float phase = focusedEntity.age * 1.73F + tickDelta * 2.4F;
        float yawImpulse = (float) Math.sin(phase * 1.31F) * intensity * 0.72F;
        float pitchImpulse = (float) Math.cos(phase * 1.87F) * intensity * 0.48F;
        float executionPulse = (float) Math.sin(zoom * Math.PI) * 0.28F;
        setRotation(getYaw() + yawImpulse, getPitch() + pitchImpulse - executionPulse);
    }
}
