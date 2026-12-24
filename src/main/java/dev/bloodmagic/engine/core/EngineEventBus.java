package dev.bloodmagic.engine.core;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Small typed event bus for communication between independent engine systems. */
public final class EngineEventBus {
    public interface Listener<T> { void onEvent(T event); }
    private final Map<Class<?>, List<Listener<?>>> listeners = new ConcurrentHashMap<Class<?>, List<Listener<?>>>();

    public <T> void subscribe(Class<T> eventType, Listener<T> listener) {
        if (eventType == null || listener == null) throw new IllegalArgumentException("Event type and listener are required");
        List<Listener<?>> list = listeners.get(eventType);
        if (list == null) {
            List<Listener<?>> created = new CopyOnWriteArrayList<Listener<?>>();
            List<Listener<?>> previous = listeners.putIfAbsent(eventType, created);
            list = previous == null ? created : previous;
        }
        list.add(listener);
    }
    public <T> void unsubscribe(Class<T> eventType, Listener<T> listener) {
        List<Listener<?>> list = listeners.get(eventType);
        if (list != null) list.remove(listener);
    }
    @SuppressWarnings("unchecked")
    public <T> void publish(T event) {
        if (event == null) return;
        List<Listener<?>> list = listeners.get(event.getClass());
        if (list == null) return;
        for (Listener<?> listener : list) ((Listener<T>) listener).onEvent(event);
    }
    public void clear() { listeners.clear(); }
}
