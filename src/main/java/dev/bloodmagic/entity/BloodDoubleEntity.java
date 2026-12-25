package dev.bloodmagic.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/** A blood double that is indistinguishable from an ordinary villager until its relic matures. */
public final class BloodDoubleEntity extends VillagerEntity {
    private static final long MATURATION_TICKS = 3L * 24000L;
    private static final String NEXT_RELIC_TICK = "BloodMagicNextRelicTick";
    private static final String RELIC_READY = "BloodMagicRelicReady";
    private long nextRelicTick;
    private boolean relicReady;

    public BloodDoubleEntity(EntityType<? extends VillagerEntity> type, World world) {
        super(type, world);
        nextRelicTick = world.getTime() + MATURATION_TICKS;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && !relicReady && getWorld().getTime() >= nextRelicTick) {
            relicReady = true;
            markDirty();
        }
    }

    public boolean hasMatureRelic() {
        if (!relicReady && getWorld().getTime() >= nextRelicTick) relicReady = true;
        return relicReady;
    }

    public void forceRelicReadyForTest() {
        relicReady = true;
        markDirty();
    }

    public boolean extractRelic() {
        if (!hasMatureRelic()) return false;
        relicReady = false;
        nextRelicTick = getWorld().getTime() + MATURATION_TICKS;
        markDirty();
        return true;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putLong(NEXT_RELIC_TICK, nextRelicTick);
        nbt.putBoolean(RELIC_READY, relicReady);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        nextRelicTick = nbt.contains(NEXT_RELIC_TICK)
                ? nbt.getLong(NEXT_RELIC_TICK) : getWorld().getTime() + MATURATION_TICKS;
        relicReady = nbt.getBoolean(RELIC_READY);
    }
}
