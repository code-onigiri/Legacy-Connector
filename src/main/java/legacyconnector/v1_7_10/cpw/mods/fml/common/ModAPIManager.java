package legacyconnector.v1_7_10.cpw.mods.fml.common;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.kylebeep.legacyconnector.core.LegacyMods;

/**
 * Which {@code @API} packages (named "Owner|part") are available. Mods ask before enabling an integration. The shim provides
 * the CoFH energy/block/item APIs itself (RF is backed by NeoForge energy); other APIs are present when the mod that owns
 * them is loaded.
 */
public class ModAPIManager {
    public static final ModAPIManager INSTANCE = new ModAPIManager();

    private static final Set<String> PROVIDED = Set.of("cofhapi", "cofhapi|energy", "cofhapi|block", "cofhapi|item", "cofhapi|core", "cofhapi|transport",
            "cofhapi|tileentity", "cofhapi|inventory", "cofhapi|world", "cofhapi|fluid", "cofhapi|audio", "cofhapi|render", "cofhapi|client");

    /**
     * FML added a container per {@code @API} package to the mod list here. APIs are not mods on NeoForge (see
     * {@link #hasAPI}), so there is nothing to inject.
     */
    public void injectAPIModContainers(java.util.List<ModContainer> mods, java.util.Map<String, ModContainer> nameLookup) {
    }

    private Map<String, String> discoveredVersions;
    private List<ModContainer> apiContainers = List.of();

    /** API containers are listed separately from active mods, with the version declared by each package. */
    public synchronized Iterable<? extends ModContainer> getAPIList() {
        Map<String, String> versions = LegacyMods.discoveredApis();
        if (discoveredVersions != versions) {
            apiContainers = versions.entrySet().stream().<ModContainer>map(api -> {
                ModMetadata metadata = new ModMetadata();
                metadata.modId = api.getKey();
                metadata.name = api.getKey();
                metadata.version = api.getValue();
                return new DummyModContainer(metadata);
            }).toList();
            discoveredVersions = versions;
        }
        return apiContainers;
    }

    public boolean hasAPI(String name) {
        if (name == null) return false;
        if (LegacyMods.discoveredApis().containsKey(name)) return true;
        String lower = name.toLowerCase(Locale.ROOT);
        if (PROVIDED.contains(lower)) return true;
        if (Loader.isModLoaded(name)) return true;
        int bar = name.indexOf('|');
        return bar > 0 && Loader.isModLoaded(name.substring(0, bar));
    }
}
