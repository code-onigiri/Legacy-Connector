package org.kylepitcock.legacyconnector.compat.fml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.function.Function;

import legacyconnector.v1_7_10.cpw.mods.fml.common.DummyModContainer;
import legacyconnector.v1_7_10.cpw.mods.fml.common.LoadController;
import legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer;
import org.junit.jupiter.api.Test;

class ActiveModOrderTest {
    private final ModContainer mainMod = new DummyModContainer();
    private final ModContainer addon = new DummyModContainer();
    private final ModContainer secondAddon = new DummyModContainer();

    @Test
    void keepsLoadOrderUntilAModReplacesTheList() {
        var mods = List.of(mainMod, addon);
        assertEquals(mods, new LoadController().mcc$order(mods, Function.identity()));
    }

    @Test
    void anEmptyReplacementDoesNotDropAnyMods() throws Exception {
        var controller = new LoadController();
        replaceActiveList(controller, List.of());
        var mods = List.of(mainMod, addon);
        assertEquals(mods, controller.mcc$order(mods, Function.identity()));
        assertEquals(List.of(), controller.getActiveModList());
    }

    @Test
    void followsAListWrittenByReflectionAndLeavesUnlistedEntriesInPlace() throws Exception {
        var controller = new LoadController();
        replaceActiveList(controller, List.of(addon, secondAddon, mainMod));
        var otherVersion = new DummyModContainer();

        assertEquals(List.of(addon, otherVersion, secondAddon, mainMod),
                controller.mcc$order(List.of(mainMod, otherVersion, addon, secondAddon), Function.identity()));
        assertEquals(List.of(addon, secondAddon, mainMod), controller.getActiveModList());
    }

    private static void replaceActiveList(LoadController controller, List<ModContainer> mods) throws Exception {
        var field = LoadController.class.getDeclaredField("activeModList");
        field.setAccessible(true);
        field.set(controller, mods);
    }
}
