package dev.bloodmagic.engine.core;

import dev.bloodmagic.engine.ability.AbilityEngine;
import dev.bloodmagic.engine.animation.AnimationEngine;
import dev.bloodmagic.engine.combat.CinematicCombatEngine;
import dev.bloodmagic.engine.config.EngineConfig;
import dev.bloodmagic.engine.magic.MagicEngine;
import dev.bloodmagic.engine.model.BloodModelEngine;
import dev.bloodmagic.engine.texture.BloodTextureEngine;
import dev.bloodmagic.engine.particle.ParticleEngine;
import dev.bloodmagic.engine.ritual.RitualEngine;
import dev.bloodmagic.engine.resource.ResourceType;

/** Shared engine composition root. Game-specific hooks call the appropriate tick methods. */
public final class BloodMagicRuntime {
    public static final ResourceType BLOOD = new ResourceType("bloodmagic:blood");
    private static final BloodMagicRuntime INSTANCE = new BloodMagicRuntime();

    private final EngineConfig config = new EngineConfig();
    private final EngineEventBus events = new EngineEventBus();
    private final AnimationEngine animations = new AnimationEngine();
    private final CinematicCombatEngine combat = new CinematicCombatEngine();
    private final BloodModelEngine models = new BloodModelEngine();
    private final BloodTextureEngine textures = new BloodTextureEngine();
    private final ParticleEngine particles = new ParticleEngine(config.getMaxParticles());
    private final MagicEngine magic = new MagicEngine();
    private final AbilityEngine abilities = new AbilityEngine();
    private final RitualEngine rituals = new RitualEngine();

    private BloodMagicRuntime() { }
    public static BloodMagicRuntime getInstance() { return INSTANCE; }
    public EngineConfig getConfig() { return config; }
    public EngineEventBus getEvents() { return events; }
    public AnimationEngine getAnimations() { return animations; }
    public CinematicCombatEngine getCombat() { return combat; }
    public BloodModelEngine getModels() { return models; }
    public BloodTextureEngine getTextures() { return textures; }
    public ParticleEngine getParticles() { return particles; }
    public MagicEngine getMagic() { return magic; }
    public AbilityEngine getAbilities() { return abilities; }
    public RitualEngine getRituals() { return rituals; }

    /** Called once per logical server tick. */
    public void tickServer() {
        animations.setMaxActivePlayers(config.getMaxActiveAnimations());
        animations.tick(1.0);
        combat.tick();
        abilities.tick();
        rituals.tick();
    }

    /** Called on the client thread; particle simulation and rendering remain client-owned. */
    public void tickClient(double deltaTicks) {
        combat.tick();
        particles.setEnabled(config.areParticlesEnabled());
        particles.setMaxParticles(config.getMaxParticles());
        particles.tick(deltaTicks);
    }
}
