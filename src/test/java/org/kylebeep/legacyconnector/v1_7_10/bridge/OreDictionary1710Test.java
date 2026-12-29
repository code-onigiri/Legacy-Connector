package org.kylebeep.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.SubscribeEvent;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class OreDictionary1710Test {
    @BeforeAll
    static void bootstrap() throws Exception {
        VanillaOreNames1710Test.bootstrap();
    }

    private static ItemStack stack(net.minecraft.world.item.Item item, int damage) {
        var legacy = ItemStack.mcc$wrap(new net.minecraft.world.item.ItemStack(item));
        return new ItemStack(legacy.getItem(), 1, damage);
    }

    @SuppressWarnings("unchecked")
    private static ArrayList<ItemStack> backing(String name) throws ReflectiveOperationException {
        var ores = OreDictionary.getOres(name);
        var list = ores.getClass().getDeclaredField("list");
        list.setAccessible(true);
        return (ArrayList<ItemStack>) list.get(ores);
    }

    private static boolean has(ItemStack stack, int id) {
        return Arrays.stream(OreDictionary.getOreIDs(stack)).anyMatch(i -> i == id);
    }

    @Test
    void wildcardAndExactIdsAreDeduplicatedAndOrderedById() throws Exception {
        String first = "testLookupEdited";
        String second = "testLookupExact";
        String third = "testLookupWildcard";
        int edited = OreDictionary.getOreID(first);
        int exact = OreDictionary.getOreID(second);
        int wildcard = OreDictionary.getOreID(third);
        ItemStack atThree = stack(Items.ELYTRA, 3);
        OreDictionary.registerOre(third, stack(Items.ELYTRA, OreDictionary.WILDCARD_VALUE));
        OreDictionary.registerOre(third, atThree);
        OreDictionary.registerOre(second, atThree);
        backing(first).add(atThree);
        Set<Integer> ids = Set.of(edited, exact, wildcard);

        assertArrayEquals(new int[] {edited, exact, wildcard}, Arrays.stream(OreDictionary.getOreIDs(atThree)).filter(ids::contains).toArray());
        assertArrayEquals(new int[] {wildcard}, Arrays.stream(OreDictionary.getOreIDs(stack(Items.ELYTRA, 4))).filter(ids::contains).toArray());
        assertArrayEquals(new int[0], OreDictionary.getOreIDs(stack(Items.DRAGON_BREATH, 0)));
        assertArrayEquals(new int[0], OreDictionary.getOreIDs(null));
    }

    private static void checkEdit(String suffix, Consumer<ArrayList<ItemStack>> edit, ItemStack original, ItemStack replacement)
            throws ReflectiveOperationException {
        String name = "testLookup" + suffix;
        int id = OreDictionary.getOreID(name);
        OreDictionary.registerOre(name, original);
        var backing = backing(name);
        assertTrue(has(original, id));
        edit.accept(backing);
        assertFalse(has(original, id));
        if (replacement != null) assertTrue(has(replacement, id));
    }

    @Test
    void editsToReflectedListsOverrideIndexedRegistrations() throws Exception {
        ItemStack original = stack(Items.TOTEM_OF_UNDYING, 0);
        ItemStack replacement = stack(Items.SHULKER_SHELL, 0);
        checkEdit("Remove", list -> list.remove(list.get(0)), original, null);
        checkEdit("Set", list -> list.set(0, replacement), original, replacement);
        checkEdit("Clear", ArrayList::clear, original, null);
        checkEdit("Iterator", list -> {
            var it = list.iterator();
            it.next();
            it.remove();
        }, original, null);
    }

    @Test
    void bulkAndSubListEditsAreTracked() throws Exception {
        ItemStack original = stack(Items.TOTEM_OF_UNDYING, 0);
        ItemStack replacement = stack(Items.SHULKER_SHELL, 0);
        checkEdit("RemoveAll", list -> list.removeAll(List.of(list.get(0))), original, null);
        checkEdit("RetainAll", list -> list.retainAll(List.of()), original, null);
        checkEdit("RemoveIf", list -> list.removeIf(s -> true), original, null);
        checkEdit("ReplaceAll", list -> list.replaceAll(s -> replacement), original, replacement);
        checkEdit("SubListSet", list -> list.subList(0, 1).set(0, replacement), original, replacement);
        checkEdit("NestedSubListClear", list -> list.subList(0, 1).subList(0, 1).clear(), original, null);

        int id = OreDictionary.getOreID("testLookupSubListAddAll");
        backing("testLookupSubListAddAll").subList(0, 0).addAll(List.of(replacement));
        assertTrue(has(replacement, id));
    }

    @Test
    void nestedDrainKeepsPendingFlagSetUntilOuterRegistrationFinishes() throws Exception {
        String first = "testLookupPendingFirst";
        String second = "testLookupPendingSecond";
        ItemStack ore = stack(Items.NETHER_STAR, 0);
        var pending = OreDictionary.class.getDeclaredField("PENDING");
        pending.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Object[]> queue = (List<Object[]>) pending.get(null);
        var hasPending = OreDictionary.class.getDeclaredField("hasPending");
        hasPending.setAccessible(true);
        var flags = new ArrayList<Boolean>();
        var listener = new Object() {
            @SubscribeEvent
            public void onOreRegistered(OreDictionary.OreRegisterEvent event) throws IllegalAccessException {
                if (event.Name.equals(first)) flags.add(hasPending.getBoolean(null));
            }
        };

        MinecraftForge.EVENT_BUS.register(listener);
        try {
            queue.add(new Object[] {first, ore});
            queue.add(new Object[] {second, ore});
            hasPending.setBoolean(null, true);

            assertTrue(has(ore, OreDictionary.getOreID(first)));
            assertTrue(has(ore, OreDictionary.getOreID(second)));
            assertEquals(List.of(true), flags);
            assertFalse(hasPending.getBoolean(null));
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }
}
