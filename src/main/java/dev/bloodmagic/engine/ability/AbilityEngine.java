package dev.bloodmagic.engine.ability;

import java.util.*;

public final class AbilityEngine {
    public enum Result { ACTIVATED, UNKNOWN_ABILITY, COOLDOWN, REQUIREMENTS_NOT_MET, INVALID_CONTEXT }
    private final Map<String, Ability> abilities = new LinkedHashMap<String, Ability>();
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<UUID, Map<String, Long>>();
    private long currentTick;

    public void register(Ability ability) {
        if (ability == null || ability.getId() == null || ability.getId().trim().isEmpty())
            throw new IllegalArgumentException("A valid ability is required");
        if (ability.getCooldownTicks() < 0) throw new IllegalArgumentException("Cooldown cannot be negative");
        if (abilities.containsKey(ability.getId())) throw new IllegalArgumentException("Duplicate ability: " + ability.getId());
        abilities.put(ability.getId(), ability);
    }
    public Result activate(String id, AbilityContext context) {
        if (context == null) return Result.INVALID_CONTEXT;
        Ability ability = abilities.get(id);
        if (ability == null) return Result.UNKNOWN_ABILITY;
        Map<String, Long> ownerCooldowns = cooldowns.get(context.getOwnerId());
        Long until = ownerCooldowns == null ? null : ownerCooldowns.get(id);
        if (until != null && currentTick < until) return Result.COOLDOWN;
        if (!ability.canActivate(context)) return Result.REQUIREMENTS_NOT_MET;
        ability.activate(context);
        if (ability.getCooldownTicks() > 0) {
            if (ownerCooldowns == null) {
                ownerCooldowns = new HashMap<String, Long>();
                cooldowns.put(context.getOwnerId(), ownerCooldowns);
            }
            ownerCooldowns.put(id, currentTick + ability.getCooldownTicks());
        }
        return Result.ACTIVATED;
    }
    public void tick() { currentTick++; }
    public long getCurrentTick() { return currentTick; }
    public int getRemainingCooldown(String id, UUID owner) {
        Map<String, Long> map = cooldowns.get(owner);
        if (map == null || !map.containsKey(id)) return 0;
        return (int) Math.max(0, map.get(id) - currentTick);
    }
}
