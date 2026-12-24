package dev.bloodmagic.engine.network;

import java.util.*;

/** Typed in-process message routing; serialization and transport belong to a loader adapter. */
public final class NetworkEngine {
    public interface Handler<T> { void handle(T message, Object connectionContext); }
    private final Map<Class<?>, Handler<?>> handlers = new HashMap<Class<?>, Handler<?>>();

    public <T> void register(Class<T> messageType, Handler<T> handler) {
        if (messageType == null || handler == null) throw new IllegalArgumentException("Message type and handler are required");
        if (handlers.containsKey(messageType)) throw new IllegalArgumentException("Handler already registered for " + messageType.getName());
        handlers.put(messageType, handler);
    }
    @SuppressWarnings("unchecked")
    public <T> boolean dispatch(T message, Object connectionContext) {
        if (message == null) return false;
        Handler<T> handler = (Handler<T>) handlers.get(message.getClass());
        if (handler == null) return false;
        handler.handle(message, connectionContext);
        return true;
    }
}
