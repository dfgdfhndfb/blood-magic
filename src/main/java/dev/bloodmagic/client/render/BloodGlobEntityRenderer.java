package dev.bloodmagic.client.render;

import dev.bloodmagic.entity.BloodGlobEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;

/** Renders the projectile as the 3D blood essence clot, not an invisible particle-only entity. */
public final class BloodGlobEntityRenderer extends FlyingItemEntityRenderer<BloodGlobEntity> {
    public BloodGlobEntityRenderer(EntityRendererFactory.Context context) {
        super(context, 1.0F, true);
    }
}