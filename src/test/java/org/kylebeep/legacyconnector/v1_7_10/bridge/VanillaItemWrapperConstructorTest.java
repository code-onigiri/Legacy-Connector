package org.kylebeep.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Every hand-written legacy class that stands for a vanilla item ({@code ItemBridge.RUNTIME_CLASSES}) needs the {@code VanillaInfo} constructor:
 * without it {@code ItemBridge.vanilla} used to build a plain Item, and a mod's {@code instanceof ItemDye} (Traincraft painting) was false.
 */
class VanillaItemWrapperConstructorTest {
    @BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        org.kylebeep.legacyconnector.core.data.TestComponents.bindLegacyMeta();
    }

    @Test
    void aBlockItemWithoutAnItemMappingUsesItsFlattenedBlockVariant() {
        var slab = new ItemBlock(new VanillaInfo("minecraft:unmapped_double_stone_slab", 43, null), Blocks.double_stone_slab);
        var stack = new ItemStack(slab, 2, 1);
        assertSame(Items.SANDSTONE_SLAB, stack.mcc$modern().getItem());
        assertSame(slab, stack.getItem());
        assertEquals(1, stack.getItemDamage());
        var copy = stack.copy();
        ItemStack.mcc$set$stackSize(copy, 1);
        assertEquals(1, ItemStack.mcc$get$stackSize(copy));
        assertEquals(2, ItemStack.mcc$get$stackSize(stack));
    }

    @Test
    void anExplicitItemMappingTakesPriorityOverTheBlockForm() {
        var wheat = new ItemBlock(new VanillaInfo("minecraft:wheat", 59, null), Blocks.wheat);
        assertSame(Items.WHEAT, ItemBridge.toModern(wheat, 1, 0).getItem());
    }

    @Test
    void aBlockWithoutAModernItemStillProducesAnEmptyStack() {
        var water = Item.getItemFromBlock(Blocks.water);
        assertTrue(ItemBridge.toModern(water, 1, 0).isEmpty());
        var slab = Item.getItemFromBlock(Blocks.double_stone_slab);
        assertTrue(ItemBridge.toModern(slab, 0, 1).isEmpty());
    }

    @Test
    void aCropBlockItemDoesNotBecomeTheFoodThatPlantsIt() {
        var carrots = new ItemBlock(new VanillaInfo("minecraft:carrots", 141, null), Blocks.carrots);
        assertTrue(ItemBridge.toModern(carrots, 1, 0).isEmpty());
    }

    @Test
    void everyHandWrittenVanillaItemClassHasTheWrapperConstructor() {
        List<String> missing = new ArrayList<>();
        for (String simple : new java.util.TreeSet<>(ItemBridge.RUNTIME_CLASSES.values())) {
            Class<?> c;
            try {
                c = Class.forName("legacyconnector.v1_7_10.net.minecraft.item." + simple, false, getClass().getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                continue; // synthesized at load time
            }
            if (Modifier.isAbstract(c.getModifiers())) continue;
            try {
                c.getConstructor(VanillaInfo.class);
            } catch (NoSuchMethodException e) {
                missing.add(simple);
            }
        }
        assertTrue(missing.isEmpty(), "hand-written classes without a VanillaInfo constructor (vanilla wrappers would be plain Items): " + missing);
    }
}
