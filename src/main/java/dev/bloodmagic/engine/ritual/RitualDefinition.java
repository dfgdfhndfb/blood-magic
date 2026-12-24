package dev.bloodmagic.engine.ritual;

/** Immutable ritual metadata. World checks are supplied by the integration layer. */
public final class RitualDefinition {
    public interface Validator { boolean isValid(Object ritualContext); }
    public interface Completion { void complete(Object ritualContext); }
    private final String id;
    private final int durationTicks;
    private final Validator validator;
    private final Completion completion;

    public RitualDefinition(String id, int durationTicks, Validator validator, Completion completion) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("Ritual id is required");
        if (durationTicks <= 0) throw new IllegalArgumentException("Ritual duration must be positive");
        if (validator == null || completion == null) throw new IllegalArgumentException("Ritual callbacks are required");
        this.id = id; this.durationTicks = durationTicks; this.validator = validator; this.completion = completion;
    }
    public String getId() { return id; }
    public int getDurationTicks() { return durationTicks; }
    public boolean isValid(Object context) { return validator.isValid(context); }
    public void complete(Object context) { completion.complete(context); }
}
