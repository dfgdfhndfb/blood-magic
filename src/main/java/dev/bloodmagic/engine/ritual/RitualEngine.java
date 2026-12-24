package dev.bloodmagic.engine.ritual;

import java.util.*;

public final class RitualEngine {
    public enum State { RUNNING, COMPLETED, CANCELLED, INVALID }
    public static final class Instance {
        private final RitualDefinition definition;
        private final Object context;
        private int elapsed;
        private State state = State.RUNNING;
        private Instance(RitualDefinition definition, Object context) {
            this.definition = definition; this.context = context;
        }
        public String getRitualId() { return definition.getId(); }
        public int getElapsedTicks() { return elapsed; }
        public double getProgress() { return Math.min(1.0, (double) elapsed / definition.getDurationTicks()); }
        public State getState() { return state; }
        public void cancel() { if (state == State.RUNNING) state = State.CANCELLED; }
    }
    private final Map<String, RitualDefinition> definitions = new LinkedHashMap<String, RitualDefinition>();
    private final List<Instance> active = new ArrayList<Instance>();

    public void register(RitualDefinition definition) {
        if (definition == null) throw new IllegalArgumentException("Ritual definition is required");
        if (definitions.containsKey(definition.getId())) throw new IllegalArgumentException("Duplicate ritual: " + definition.getId());
        definitions.put(definition.getId(), definition);
    }
    public Instance start(String id, Object context) {
        RitualDefinition definition = definitions.get(id);
        if (definition == null || !definition.isValid(context)) return null;
        Instance instance = new Instance(definition, context);
        active.add(instance);
        return instance;
    }
    public void tick() {
        Iterator<Instance> iterator = active.iterator();
        while (iterator.hasNext()) {
            Instance instance = iterator.next();
            if (instance.state != State.RUNNING) { iterator.remove(); continue; }
            if (!instance.definition.isValid(instance.context)) {
                instance.state = State.INVALID; iterator.remove(); continue;
            }
            instance.elapsed++;
            if (instance.elapsed >= instance.definition.getDurationTicks()) {
                instance.definition.complete(instance.context);
                instance.state = State.COMPLETED;
                iterator.remove();
            }
        }
    }
    public List<Instance> getActiveRituals() {
        return Collections.unmodifiableList(new ArrayList<Instance>(active));
    }
}
