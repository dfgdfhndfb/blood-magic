package dev.bloodmagic.engine.persistence;

/** Delegates durable storage to a platform adapter; core does not assume a file format. */
public final class PersistenceEngine {
    public interface Adapter {
        byte[] read(String key);
        void write(String key, byte[] data);
        void delete(String key);
    }
    private final Adapter adapter;
    public PersistenceEngine(Adapter adapter) {
        if (adapter == null) throw new IllegalArgumentException("Persistence adapter is required");
        this.adapter = adapter;
    }
    public byte[] load(String key) {
        requireKey(key);
        byte[] data = adapter.read(key);
        return data == null ? null : data.clone();
    }
    public void save(String key, byte[] data) {
        requireKey(key);
        if (data == null) throw new IllegalArgumentException("Data is required");
        adapter.write(key, data.clone());
    }
    public void delete(String key) { requireKey(key); adapter.delete(key); }
    private void requireKey(String key) {
        if (key == null || key.trim().isEmpty()) throw new IllegalArgumentException("Storage key is required");
    }
}
