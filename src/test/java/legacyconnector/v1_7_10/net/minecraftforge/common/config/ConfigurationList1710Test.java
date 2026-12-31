package legacyconnector.v1_7_10.net.minecraftforge.common.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationList1710Test {
    @TempDir
    Path directory;

    @Test
    void preservesBlankEntriesWithoutAddingEntriesToEmptyLists() throws Exception {
        var file = directory.resolve("lists.cfg");
        Files.writeString(file, "qedcrafting {\n S:QEDItems <\n \n >\n S:Mixed <\n first\n\n last\n \n >\n S:Empty <\n >\n}\n");
        var config = new Configuration(file.toFile());
        for (int i = 0; i < 2; i++) {
            assertArrayEquals(new String[] {""}, config.get("qedcrafting", "QEDItems", new String[] {"default"}).getStringList());
            assertArrayEquals(new String[] {"first", "", "last", ""}, config.get("qedcrafting", "Mixed", new String[0]).getStringList());
            assertArrayEquals(new String[0], config.get("qedcrafting", "Empty", new String[] {"default"}).getStringList());
            config.save();
            config.load();
        }
    }

    @Test
    void rejectsUnclosedListsWithBlankEntries() throws Exception {
        var file = directory.resolve("unclosed.cfg");
        var config = new Configuration(file.toFile());
        Files.writeString(file, "qedcrafting {\n S:QEDItems <\n \n");
        assertThrows(RuntimeException.class, config::load);
    }
}
