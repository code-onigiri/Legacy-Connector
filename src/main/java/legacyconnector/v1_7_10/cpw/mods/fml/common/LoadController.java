package legacyconnector.v1_7_10.cpw.mods.fml.common;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** FML's mod load controller; coremod containers receive one when they register their event bus. */
public class LoadController {
    /** FML's lifecycle bus (one for the game); the lifecycle posts its events to it too (see Loader's coremod buses). */
    private static final com.google.common.eventbus.EventBus MASTER = new com.google.common.eventbus.EventBus("FMLMainChannel");
    private final com.google.common.eventbus.EventBus masterChannel = MASTER;
    /**
     * FML's field for the mod whose code runs (registrations are attributed to it). One for the game, so it is static here; mods that read it and
     * put another mod's container into it by reflection (to register an entry under that mod) find it as in FML.
     */
    private static volatile ModContainer activeContainer;

    public static ModContainer mcc$active() {
        return activeContainer;
    }

    public static void mcc$setActive(ModContainer container) {
        activeContainer = container;
    }

    public static com.google.common.eventbus.EventBus mcc$master() {
        return MASTER;
    }

    public LoadController() {
    }

    /** FML's mod order; mods can replace this list by reflection during preInit. */
    private List<ModContainer> activeModList;

    public List<ModContainer> getActiveModList() {
        return activeModList != null ? activeModList : Loader.instance().getModList();
    }

    /** Follow the active list without moving records whose containers it does not list. */
    public <T> List<T> mcc$order(List<T> mods, Function<? super T, ?> containerOf) {
        List<ModContainer> active = activeModList;
        if (active == null || active.isEmpty()) return mods;
        Map<Object, Integer> ranks = new IdentityHashMap<>();
        for (ModContainer c : active) ranks.putIfAbsent(c, ranks.size());
        List<T> listed = new ArrayList<>();
        for (T mod : mods) if (ranks.containsKey(containerOf.apply(mod))) listed.add(mod);
        listed.sort(Comparator.comparing(mod -> ranks.get(containerOf.apply(mod))));
        var next = listed.iterator();
        List<T> out = new ArrayList<>(mods.size());
        for (T mod : mods) out.add(ranks.containsKey(containerOf.apply(mod)) ? next.next() : mod);
        return out;
    }

    /**
     * Phantom: FML's per-mod lifecycle channels (mod id -> the Guava bus each mod's own state events were posted to). Libraries
     * subscribe to every channel by reflection to hear each mod's preInit (WeaponMod's bundled MCLib); see {@link #mcc$get$eventChannels}.
     */
    @Deprecated
    private com.google.common.collect.ImmutableMap<String, com.google.common.eventbus.EventBus> eventChannels;
    private static final java.util.Map<String, com.google.common.eventbus.EventBus> CHANNELS = new java.util.concurrent.ConcurrentHashMap<>();

    /** One channel per legacy mod known at the time of the read, made on demand (no subscriber: nothing is posted). */
    public static com.google.common.collect.ImmutableMap<String, com.google.common.eventbus.EventBus> mcc$get$eventChannels(LoadController controller) {
        com.google.common.collect.ImmutableMap.Builder<String, com.google.common.eventbus.EventBus> out = com.google.common.collect.ImmutableMap.builder();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (var mod : org.kylebeep.legacyconnector.core.LegacyMods.ordered()) {
            if (!org.kylebeep.legacyconnector.core.LegacyMods.family(mod.version).equals("1.7.10") || !seen.add(mod.legacyId)) continue;
            out.put(mod.legacyId, mcc$channel(mod.legacyId));
        }
        return out.build();
    }

    /** The lifecycle channel of a mod (its container's {@code eventBus}). */
    public static com.google.common.eventbus.EventBus mcc$channel(String modId) {
        return CHANNELS.computeIfAbsent(modId, com.google.common.eventbus.EventBus::new);
    }

    /** After the mod's own handlers ran (FML registered its container first on the channel): the others subscribed to the channel hear the event. */
    public static void mcc$postToChannel(String modId, Object event) {
        com.google.common.eventbus.EventBus bus = modId == null ? null : CHANNELS.get(modId);
        if (bus != null) bus.post(event);
    }

    /** A mod reports an error while loading: logged against the mod (the layer decides itself whether the pack still starts). */
    public void errorOccurred(ModContainer mod, Throwable error) {
        String id = mod == null ? "unknown" : mod.getModId();
        org.apache.logging.log4j.LogManager.getLogger("LegacyConnector").error("Mod {} reported a loading error", id, error);
    }

    /** FML's {@code modStates}, as the last state of each mod id: every lifecycle event a mod went through leaves its state here. */
    private static final java.util.Map<String, LoaderState.ModState> STATES = new java.util.concurrent.ConcurrentHashMap<>();

    /** A mod went through a lifecycle event (or failed one). */
    public static void mcc$modState(String modId, LoaderState.ModState state) {
        if (modId != null && state != null) STATES.put(modId, state);
    }

    /** FML's {@code getModState}: the last state the mod reached; a mod without any is AVAILABLE. */
    LoaderState.ModState getModState(ModContainer mod) {
        return STATES.getOrDefault(mod.getModId(), LoaderState.ModState.AVAILABLE);
    }
}
