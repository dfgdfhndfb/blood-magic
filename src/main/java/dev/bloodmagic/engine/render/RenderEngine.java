package dev.bloodmagic.engine.render;

import java.util.*;

/** Renderer-independent command queue. A client adapter translates commands into game draw calls. */
public final class RenderEngine {
    public interface Backend { void render(Command command, float partialTick); }
    public static final class Command {
        public final String layer, effectId;
        public final Object payload;
        public final double x, y, z;
        public Command(String layer, String effectId, Object payload, double x, double y, double z) {
            if (layer == null || effectId == null) throw new IllegalArgumentException("Layer and effect id are required");
            this.layer = layer; this.effectId = effectId; this.payload = payload;
            this.x = x; this.y = y; this.z = z;
        }
    }
    private final List<Command> pending = new ArrayList<Command>();
    public void submit(Command command) { if (command != null) pending.add(command); }
    public void flush(Backend backend, float partialTick) {
        if (backend == null) throw new IllegalArgumentException("Render backend is required");
        for (Command command : pending) backend.render(command, partialTick);
        pending.clear();
    }
    public void clear() { pending.clear(); }
    public int getPendingCount() { return pending.size(); }
}
