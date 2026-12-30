package legacyconnector.v1_7_10;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.cpw.mods.fml.common.LoadController;
import legacyconnector.v1_7_10.cpw.mods.fml.common.Loader;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.ASMEventHandler;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.EventBus;
import legacyconnector.v1_7_10.cpw.mods.fml.common.registry.GameRegistry;
import legacyconnector.v1_7_10.net.minecraft.command.CommandBase;
import legacyconnector.v1_7_10.net.minecraft.command.IAdminCommand;
import legacyconnector.v1_7_10.net.minecraft.command.ICommand;
import legacyconnector.v1_7_10.net.minecraft.command.ICommandSender;
import legacyconnector.v1_7_10.net.minecraft.init.Items;
import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingDropsEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerDropsEvent;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.ShapelessOreRecipe;
import net.neoforged.fml.loading.FMLPaths;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylebeep.legacyconnector.GameForTests;
import org.kylebeep.legacyconnector.core.LegacyModRecord;
import org.kylebeep.legacyconnector.core.data.TestComponents;
import org.kylebeep.legacyconnector.v1_7_10.LegacyModContainer1710;

/** Mods cast to, and listen for, what a class of 1.7.10 extends or implements. */
class OldParents1710Test {
    @BeforeAll static void boot(@TempDir java.nio.file.Path gameDir) {
        if (FMLPaths.GAMEDIR.get() == null) FMLPaths.loadAbsolutePaths(gameDir);
        GameForTests.boot();
        TestComponents.bindLegacyMeta();
    }

    private static void is(String type, String... parents) throws ClassNotFoundException {
        var loader = OldParents1710Test.class.getClassLoader();
        for (String parent : parents) {
            assertTrue(Class.forName("legacyconnector.v1_7_10." + parent, false, loader).isAssignableFrom(Class.forName("legacyconnector.v1_7_10." + type, false, loader)),
                    type + " is a " + parent);
        }
    }

    @Test void theGamesClassesKeepTheirParents() throws ClassNotFoundException {
        is("net.minecraft.client.renderer.texture.DynamicTexture", "net.minecraft.client.renderer.texture.AbstractTexture");
        is("net.minecraft.client.renderer.texture.TextureMap", "net.minecraft.client.renderer.texture.AbstractTexture");
        is("net.minecraft.client.renderer.texture.TextureManager", "net.minecraft.client.resources.IResourceManagerReloadListener");
        is("net.minecraft.client.renderer.RenderGlobal", "net.minecraft.world.IWorldAccess");
        is("net.minecraft.client.gui.achievement.GuiAchievement", "net.minecraft.client.gui.Gui");
        is("net.minecraft.block.BlockCactus", "net.minecraftforge.common.IPlantable");
        is("net.minecraft.block.BlockDoublePlant", "net.minecraftforge.common.IShearable");
        is("net.minecraft.block.BlockRedstoneComparator", "net.minecraft.block.ITileEntityProvider");
        is("net.minecraft.entity.passive.EntityVillager", "net.minecraft.entity.INpc", "net.minecraft.entity.passive.IAnimals");
        is("net.minecraft.entity.item.EntityMinecartHopper", "net.minecraft.tileentity.IHopper");
        is("net.minecraft.command.ServerCommandManager", "net.minecraft.command.IAdminCommand");
        is("net.minecraftforge.client.model.techne.TechneModel", "net.minecraft.client.model.ModelBase");
        is("cpw.mods.fml.client.FMLClientHandler", "cpw.mods.fml.common.IFMLSidedHandler");
        is("cpw.mods.fml.server.FMLServerHandler", "cpw.mods.fml.common.IFMLSidedHandler");
        is("net.minecraftforge.event.entity.player.PlayerDropsEvent", "net.minecraftforge.event.entity.living.LivingDropsEvent");
        is("net.minecraftforge.event.terraingen.PopulateChunkEvent", "net.minecraftforge.event.terraingen.ChunkProviderEvent");
        is("net.minecraftforge.event.brewing.PotionBrewEvent$Post", "net.minecraftforge.event.brewing.PotionBrewedEvent", "net.minecraftforge.event.brewing.PotionBrewEvent");
    }

    @Test void aPlayersDropsReachWhoeverListensForAnyDrops() {
        var bus = new legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.EventBus();
        var heard = new Listener1710();
        bus.register(heard);
        assertTrue(bus.mcc$hasListeners(PlayerDropsEvent.class));
        var event = new PlayerDropsEvent(null, legacyconnector.v1_7_10.net.minecraft.util.DamageSource.generic, new ArrayList<>(), true);
        bus.post(event);
        assertEquals(List.of(event), heard.drops);
        assertEquals(0, event.lootingLevel, "nobody killed the player");
    }

    public static class Listener1710 {
        public final List<LivingDropsEvent> drops = new ArrayList<>();

        @legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void drops(LivingDropsEvent event) {
            drops.add(event);
        }
    }

    @Test void listenersReportTheModThatRegisteredThem() {
        var bus = new EventBus();
        var owned = new Listener1710();
        var unowned = new Listener1710();
        var owner = testOwner();
        var previous = LoadController.mcc$active();
        try {
            LoadController.mcc$setActive(owner);
            bus.register(owned);
            LoadController.mcc$setActive(null);
            bus.register(unowned);
        } finally {
            LoadController.mcc$setActive(previous);
        }
        var listeners = EventBus.mcc$get$listeners(bus);
        assertSame(owner, ((ASMEventHandler) listeners.get(owned).getFirst()).owner);
        assertSame(Loader.instance().getMinecraftModContainer(), ((ASMEventHandler) listeners.get(unowned).getFirst()).owner);
        var event = new PlayerDropsEvent(null, legacyconnector.v1_7_10.net.minecraft.util.DamageSource.generic, new ArrayList<>(), true);
        var handlers = java.util.Arrays.stream(event.getListenerList().getListeners(bus.mcc$busId()))
                .filter(ASMEventHandler.class::isInstance).map(ASMEventHandler.class::cast).toList();
        assertEquals(2, handlers.size());
        for (var handler : handlers) assertSame(((ASMEventHandler) listeners.get(handler.mcc$owner()).getFirst()).owner, handler.owner);
    }

    @Test void deprecatedItemNamespaceDoesNotOverrideTheRegisteringMod() {
        var previous = LoadController.mcc$active();
        var item = GameRegistry.findItem("minecraft", "brush");
        assertNotNull(item);
        try {
            LoadController.mcc$setActive(testOwner());
            GameRegistry.registerItem(item, "registered_item", "unrelated");
        } finally {
            LoadController.mcc$setActive(previous);
        }
        assertSame(item, GameRegistry.findItem("owner_test", "registered_item"));
        assertNull(GameRegistry.findItem("unrelated", "registered_item"));
    }

    private static LegacyModContainer1710 testOwner() {
        var metadata = new com.google.gson.JsonObject();
        metadata.addProperty("modernId", "owner_test");
        metadata.addProperty("version", "1");
        return new LegacyModContainer1710(new LegacyModRecord("1.7.10", "owner_test", Listener1710.class.getName(), null, null, metadata));
    }

    @Test void shapelessRecipesMatchTheirCurrentInputs() {
        var recipe = new ShapelessOreRecipe(Items.stick);
        var inventory = new InventoryCrafting(null, 1, 1);
        assertTrue(recipe.getInput().isEmpty());
        var inputs = recipe.getInput();
        inputs.add(new ItemStack(Items.paper));
        assertSame(inputs, recipe.getInput());
        assertEquals(1, recipe.getRecipeSize());
        inventory.setInventorySlotContents(0, new ItemStack(Items.paper));
        assertTrue(recipe.matches(inventory, null));
        inputs.set(0, new ItemStack(Items.coal));
        assertFalse(recipe.matches(inventory, null));
        inputs.clear();
        assertEquals(0, recipe.getRecipeSize());
        assertFalse(recipe.matches(inventory, null));
    }

    @Test void extendedBiomeRegistrationLeavesVanillaBiomesIntact() {
        var biomes = BiomeGenBase.getBiomeGenArray();
        assertSame(BiomeGenBase.plains, biomes[BiomeGenBase.plains.biomeID]);
        assertNull(biomes[300]);
        try {
            var biome = new BiomeGenBase(300);
            assertSame(biome, BiomeGenBase.getBiomeGenArray()[300]);
            assertFalse(BiomeGenBase.mcc$climateChanges().containsKey(biome));
        } finally {
            biomes[300] = null;
        }
        assertSame(BiomeGenBase.ocean, BiomeGenBase.getBiome(biomes.length));
    }

    @Test void aModsAnnouncerIsAsked() {
        List<String> told = new ArrayList<>();
        try {
            CommandBase.setAdminCommander(new IAdminCommand() {
                @Override public void notifyOperators(ICommandSender sender, ICommand command, int flags, String message, Object[] args) {
                    told.add(flags + message);
                }
            });
            CommandBase.notifyOperators(null, null, 1, "said");
            assertEquals(List.of("1said"), told);
        } finally {
            CommandBase.setAdminCommander(null);
        }
    }
}
