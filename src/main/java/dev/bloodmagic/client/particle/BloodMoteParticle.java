package dev.bloodmagic.client.particle;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;

public final class BloodMoteParticle extends SpriteBillboardParticle {
    private final SpriteProvider sprites;
    private final float baseScale;
    private final float phase;
    private final float spin;

    private BloodMoteParticle(SpriteProvider sprites, ClientWorld world, double x, double y, double z,
                              double vx, double vy, double vz) {
        super(world, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.baseScale = 0.022F + random.nextFloat() * 0.016F;
        this.phase = random.nextFloat() * 6.2831855F;
        this.spin = (random.nextBoolean() ? 1 : -1) * (0.025F + random.nextFloat() * 0.035F);
        this.scale = baseScale;
        this.maxAge = 14 + random.nextInt(7);
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.collidesWithWorld = false;
        this.setSprite(sprites);
        this.setColor(1.0F, 0.30F, 0.36F);
        this.setAlpha(1.0F);
        this.angle = this.prevAngle = phase;
    }

    @Override
    public void tick() {
        super.tick();
        if (dead) return;
        float progress = (float)age / maxAge;
        float pulse = 0.92F + 0.08F * (float)Math.sin((age + phase) * 0.45F);
        this.scale = baseScale * pulse;
        this.angle += spin;
        this.setSpriteForAge(sprites);
        this.velocityX = this.velocityX * 0.95 + Math.sin(phase + age * 0.22) * 0.0007;
        this.velocityY = this.velocityY * 0.96 - 0.0015;
        this.velocityZ = this.velocityZ * 0.95 + Math.cos(phase + age * 0.22) * 0.0007;
        this.setAlpha(Math.min(1.0F, (1.0F - progress) * 2.2F));
    }

    @Override public int getBrightness(float tint) { return super.getBrightness(tint); }
    @Override public ParticleTextureSheet getType() { return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT; }

    public static final class Factory implements ParticleFactory<SimpleParticleType> {
        private final SpriteProvider sprites;
        public Factory(SpriteProvider sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new BloodMoteParticle(sprites, world, x, y, z, vx, vy, vz);
        }
    }
}
