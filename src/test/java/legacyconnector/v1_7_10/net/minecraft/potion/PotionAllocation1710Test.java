package legacyconnector.v1_7_10.net.minecraft.potion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PotionAllocation1710Test {
    @Test
    void relocationLeavesLowSlotsAvailableForLegacyAllocators() {
        var slots = new Potion[352];
        Arrays.fill(slots, 1, 30, Potion.moveSpeed);
        Arrays.fill(slots, 42, 84, Potion.moveSpeed);
        for (int i = 0; i < 6; i++) {
            int relocated = Potion.mcc$relocationId(slots);
            assertEquals(255 - i, relocated);
            slots[relocated] = Potion.moveSpeed;
        }
        Arrays.fill(slots, 32, 35, Potion.moveSpeed);
        int next = 1;
        for (int i = 0; i < 9; i++) {
            while (slots[next] != null) next++;
            slots[next] = Potion.moveSpeed;
        }
        assertEquals(41, next);
    }

    @Test
    void relocationGrowsShortArraysAndFallsBackBeyondTheByteRange() {
        assertEquals(255, Potion.mcc$relocationId(new Potion[0]));
        var slots = new Potion[300];
        Arrays.fill(slots, Potion.moveSpeed);
        slots[267] = null;
        assertEquals(267, Potion.mcc$relocationId(slots));
        slots[267] = Potion.moveSpeed;
        assertEquals(slots.length, Potion.mcc$relocationId(slots));
    }
}
