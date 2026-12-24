package dev.bloodmagic.client.particle;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DefaultParticleType;

public final class BloodMoteParticle extends SpriteBillboardParticle {
    private final SpriteProvider sprites;
    private final float baseScale;
    private final float phase;

    private BloodMoteParticle(SpriteProvider sprites, ClientWorld world, double x, double y, double z,
                              double vx, double vy, double vz) {
        super(sprites, world, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.baseScale = 0.16F + random.nextFloat() * 0.12F;
        this.phase = random.nextFloat() * 6.2831855F;
        this.scale = baseScale;
        this.maxAge = 13 + random.nextInt(9);
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.collidesWithWorld = false;
        this.setSpriteForAge(sprites);
        this.setColor(1.0F, 0.78F, 0.82F);
        this.setAlpha(0.96F);
    }

    @Override
    public void tick() {
        super.tick();
        if (dead) return;
        float pulse = 0.82F + 0.25F * (float)Math.sin((age + phase) * 0.72F);
        this.scale = baseScale * pulse;
        this.setSpriteForAge(sprites);
        this.velocityX *= 0.91;
        this.velocityY = this.velocityY * 0.91 + 0.002;
        this.velocityZ *= 0.91;
        this.setAlpha(Math.max(0.0F, 1.0F - (float)age / maxAge));
    }

    @Override public int getBrightness(float tint) { return 15728880; }
    @Override public ParticleTextureSheet getType() { return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT; }

    public static final class Factory implements ParticleFactory<DefaultParticleType> {
        private final SpriteProvider sprites;
        public Factory(SpriteProvider sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(DefaultParticleType type, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new BloodMoteParticle(sprites, world, x, y, z, vx, vy, vz);
        }
    }
}