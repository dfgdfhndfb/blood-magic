package dev.bloodmagic.engine.magic;

/** A single executable magic action, independent of Minecraft APIs. */
public interface MagicOperation {
    String getId();
    boolean canExecute(MagicContext context);
    void execute(MagicContext context);
}
