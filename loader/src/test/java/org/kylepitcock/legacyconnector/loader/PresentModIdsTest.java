package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PresentModIdsTest {
    @Test
    void includesMetadataAndDiscoveredContainerIdsWithoutDuplicates() {
        var jar = new LegacyJar(Path.of("library.jar"));
        jar.version = LegacyVersion.V1_7_10;
        var mod = new LegacyModDecl();
        mod.legacyId = "Library";
        jar.mods.add(mod);
        jar.containerModIds.addAll(List.of("Library", "CoreMetadata"));
        jar.containerMod = new LegacyModDecl();
        jar.containerMod.legacyId = "CoreDiscovered";

        var present = new ArrayList<String>();
        var tagged = new ArrayList<String>();
        LegacyModLocator.addPresentModIds(jar, present, tagged);
        assertEquals(List.of("Library", "CoreMetadata", "CoreDiscovered"), present);
        assertEquals(List.of("1.7.10:Library", "1.7.10:CoreMetadata", "1.7.10:CoreDiscovered"), tagged);

        LegacyModLocator.addPresentModIds(new LegacyJar(Path.of("empty.jar")), present, tagged);
        assertEquals(3, present.size());
        assertEquals(3, tagged.size());
    }
}
