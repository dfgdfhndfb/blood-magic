package dev.bloodmagic.engine.ability;

/** Implementations define their own requirements, cooldown and execution behavior. */
public interface Ability {
    String getId();
    int getCooldownTicks();
    boolean canActivate(AbilityContext context);
    void activate(AbilityContext context);
}
