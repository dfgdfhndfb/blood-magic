package dev.bloodmagic.client.particle;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;

/** Thin, low-opacity red vapour; intentionally much quieter than the blood motes. */
public final class BloodVaporParticle extends SpriteBillboardParticle {
    private final SpriteProvider sprites;
    private final float baseScale;

    private BloodVaporParticle(SpriteProvider sprites, ClientWorld world, double x, double y, double z,
                               double vx, double vy, double vz) {
        super(world, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.baseScale = 0.045F + random.nextFloat() * 0.025F;
        this.scale = baseScale * 0.55F;
        this.maxAge = 34 + random.nextInt(14);
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.collidesWithWorld = false;
        this.setSprite(sprites);
        this.setColor(0.42F, 0.035F, 0.075F);
        this.setAlpha(0.22F);
    }

    @Override
    public void tick() {
        super.tick();
        if (dead) return;
        float progress = (float) age / maxAge;
        this.scale = baseScale * (0.55F + progress * 0.95F);
        this.setSpriteForAge(sprites);
        this.velocityX *= 0.94;
        this.velocityY = this.velocityY * 0.94 + 0.0007;
        this.velocityZ *= 0.94;
        this.setAlpha(0.22F * Math.max(0.0F, 1.0F - progress));
    }

    @Override public int getBrightness(float tint) { return 11000000; }
    @Override public ParticleTextureSheet getType() { return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT; }

    public static final class Factory implements ParticleFactory<SimpleParticleType> {
        private final SpriteProvider sprites;
        public Factory(SpriteProvider sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new BloodVaporParticle(sprites, world, x, y, z, vx, vy, vz);
        }
    }
}
