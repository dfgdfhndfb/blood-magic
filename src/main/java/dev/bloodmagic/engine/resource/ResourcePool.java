package dev.bloodmagic.engine.resource;

import java.util.*;

/** Thread-safe resource account with per-resource capacity and atomic spending. */
public final class ResourcePool {
    private static final Object TRANSFER_LOCK = new Object();
    private final Map<ResourceType, Double> amounts = new HashMap<ResourceType, Double>();
    private final Map<ResourceType, Double> capacities = new HashMap<ResourceType, Double>();

    public synchronized void setCapacity(ResourceType type, double capacity) {
        requireType(type);
        if (Double.isNaN(capacity) || capacity < 0) throw new IllegalArgumentException("Capacity must be non-negative");
        capacities.put(type, capacity);
        double current = get(type);
        if (current > capacity) amounts.put(type, capacity);
    }
    public synchronized double getCapacity(ResourceType type) {
        requireType(type);
        Double value = capacities.get(type);
        return value == null ? Double.POSITIVE_INFINITY : value;
    }
    public synchronized double get(ResourceType type) {
        requireType(type);
        Double value = amounts.get(type);
        return value == null ? 0.0 : value;
    }
    public synchronized double add(ResourceType type, double amount) {
        requireAmount(amount);
        double before = get(type);
        double accepted = Math.min(amount, Math.max(0.0, getCapacity(type) - before));
        amounts.put(type, before + accepted);
        return accepted;
    }
    public synchronized boolean canSpend(ResourceType type, double amount) {
        requireAmount(amount);
        return get(type) >= amount;
    }
    public synchronized boolean spend(ResourceType type, double amount) {
        requireAmount(amount);
        double current = get(type);
        if (current < amount) return false;
        amounts.put(type, current - amount);
        return true;
    }
    /** Uses a shared transfer lock to avoid lock-order deadlocks between opposite transfers. */
    public boolean transferTo(ResourceType type, double amount, ResourcePool target) {
        if (target == null || target == this) return false;
        requireType(type);
        requireAmount(amount);
        synchronized (TRANSFER_LOCK) {
            synchronized (this) {
                synchronized (target) {
                    double sourceAmount = get(type);
                    double targetAmount = target.get(type);
                    if (sourceAmount < amount || targetAmount + amount > target.getCapacity(type)) return false;
                    amounts.put(type, sourceAmount - amount);
                    target.amounts.put(type, targetAmount + amount);
                    return true;
                }
            }
        }
    }
    public synchronized Map<ResourceType, Double> snapshot() {
        return Collections.unmodifiableMap(new HashMap<ResourceType, Double>(amounts));
    }
    private static void requireType(ResourceType type) {
        if (type == null) throw new IllegalArgumentException("Resource type is required");
    }
    private static void requireAmount(double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount < 0)
            throw new IllegalArgumentException("Amount must be finite and non-negative");
    }
}
