package dev.bloodmagic.engine.resource;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResourcePoolTest {
    @Test
    void capacityAndSpendingAreEnforced() {
        ResourceType blood = new ResourceType("bloodmagic:blood");
        ResourcePool pool = new ResourcePool();
        pool.setCapacity(blood, 100);
        assertEquals(75.0, pool.add(blood, 75), 0.0001);
        assertEquals(25.0, pool.add(blood, 50), 0.0001);
        assertFalse(pool.spend(blood, 101));
        assertTrue(pool.spend(blood, 40));
        assertEquals(60.0, pool.get(blood), 0.0001);
    }

    @Test
    void transferIsAtomicWhenTargetHasNoCapacity() {
        ResourceType blood = new ResourceType("bloodmagic:blood");
        ResourcePool source = new ResourcePool();
        ResourcePool target = new ResourcePool();
        source.add(blood, 50);
        target.setCapacity(blood, 10);
        assertFalse(source.transferTo(blood, 20, target));
        assertEquals(50.0, source.get(blood), 0.0001);
        assertEquals(0.0, target.get(blood), 0.0001);
    }
}
