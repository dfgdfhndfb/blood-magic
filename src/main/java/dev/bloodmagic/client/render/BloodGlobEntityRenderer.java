package dev.bloodmagic.client.render;

import dev.bloodmagic.entity.BloodGlobEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;

/** The projectile's visible shell is currently supplied by its particle trail. */
public final class BloodGlobEntityRenderer extends EntityRenderer<BloodGlobEntity> {
    private static final Identifier TEXTURE = Identifier.ofVanilla("textures/particle/soul_0.png");

    public BloodGlobEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
    }

    @Override
    public Identifier getTexture(BloodGlobEntity entity) {
        return TEXTURE;
    }
}
