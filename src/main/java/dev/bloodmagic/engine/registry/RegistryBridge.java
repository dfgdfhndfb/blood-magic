package dev.bloodmagic.engine.registry;

/** The loader-specific module implements this bridge to register actual game objects. */
public interface RegistryBridge {
    void registerItem(String id, Object itemDefinition);
    void registerBlock(String id, Object blockDefinition);
    void registerEntity(String id, Object entityDefinition);
    void registerSound(String id, Object soundDefinition);
}
