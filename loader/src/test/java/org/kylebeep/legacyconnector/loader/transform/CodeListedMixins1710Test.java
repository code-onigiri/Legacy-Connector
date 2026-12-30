package org.kylebeep.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylebeep.legacyconnector.loader.LegacyJar;
import org.kylebeep.legacyconnector.loader.LegacyVersion;
import org.kylebeep.legacyconnector.loader.shim.ClassInfo;
import org.kylebeep.legacyconnector.loader.shim.ShimIndex;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/** 1.7.10 configs whose mixins the mod's code lists at launch: what their mixins add to legacy API classes is there without asking that code. */
public class CodeListedMixins1710Test implements Opcodes {
    private static final String M = "Lorg/spongepowered/asm/mixin/";
    private static final String SHIM = "legacyconnector/v1_7_10/net/minecraft/";
    private static final String TESSELLATOR = SHIM + "client/renderer/Tessellator", SKULL = SHIM + "tileentity/TileEntitySkull";

    private final Map<String, ClassNode> nodes = new LinkedHashMap<>();

    private ClassNode type(String name, int access) {
        ClassNode n = new ClassNode();
        n.version = V1_8;
        n.access = ACC_PUBLIC | access;
        n.name = name;
        n.superName = "java/lang/Object";
        nodes.put(name, n);
        return n;
    }

    /** A mixin that adds {@code duck} with its method and changes a method of the game. */
    private ClassNode mixin(String name, String target, String duck) {
        ClassNode n = type(name, ACC_ABSTRACT);
        AnnotationNode a = new AnnotationNode(M + "Mixin;");
        a.values = new ArrayList<>(List.of("value", new ArrayList<>(List.of(Type.getObjectType(target)))));
        n.invisibleAnnotations = new ArrayList<>(List.of(a));
        if (duck != null) {
            type(duck, ACC_ABSTRACT | ACC_INTERFACE).methods.add(new MethodNode(ACC_PUBLIC | ACC_ABSTRACT, "lib$is", "()Z", null, null));
            n.interfaces = new ArrayList<>(List.of(duck));
            MethodNode is = new MethodNode(ACC_PUBLIC, "lib$is", "()Z", null, null);
            is.visitInsn(ICONST_1);
            is.visitInsn(IRETURN);
            n.methods.add(is);
        }
        MethodNode change = new MethodNode(ACC_PRIVATE, "change", "()V", null, null);
        change.visitInsn(RETURN);
        AnnotationNode inject = new AnnotationNode(M + "injection/Inject;");
        inject.values = new ArrayList<>(List.of("method", new ArrayList<>(List.of("draw"))));
        change.visibleAnnotations = new ArrayList<>(List.of(inject));
        n.methods.add(change);
        return n;
    }

    private Map<String, JsonObject> applied(Set<String> dropped, String... configs) {
        return applied(dropped, Map.of(), configs);
    }

    private Map<String, JsonObject> applied(Set<String> dropped, String json, String[] configs) {
        return applied(dropped, Map.of(), java.util.function.UnaryOperator.identity(), configFiles(json, configs), "CLIENT");
    }

    private Map<String, JsonObject> applied(Set<String> dropped, Map<String, List<String>> selected, String... configs) {
        return applied(dropped, selected, java.util.function.UnaryOperator.identity(), configs);
    }

    private Map<String, JsonObject> applied(Set<String> dropped, Map<String, List<String>> selected, java.util.function.UnaryOperator<String> classMap, String... configs) {
        return applied(dropped, selected, classMap, configFiles("{\"package\": \"lib.mixins\"}", configs), "CLIENT");
    }

    private static Map<String, byte[]> configFiles(String json, String[] configs) {
        Map<String, byte[]> files = new LinkedHashMap<>();
        for (String c : configs) files.put(c, json.getBytes(StandardCharsets.UTF_8));
        return files;
    }

    private Map<String, JsonObject> applied(Set<String> dropped, Map<String, List<String>> selected,
            java.util.function.UnaryOperator<String> classMap, Map<String, byte[]> files, String side) {
        Map<String, ClassInfo> shim = new HashMap<>();
        for (String c : List.of("java/lang/Object", TESSELLATOR, SKULL)) shim.put(c, new ClassInfo(c, c.startsWith("java") ? null : "java/lang/Object", List.of(), ACC_PUBLIC));
        shim.get(TESSELLATOR).methods.put("draw()I", ACC_PUBLIC);
        Hierarchy h = new Hierarchy(new ShimIndex(shim), getClass().getClassLoader(), Map.of(), LegacyVersion.V1_7_10);
        for (ClassNode n : nodes.values()) h.addLocal(ClassInfo.of(n));
        LegacyJar jar = new LegacyJar(Path.of("lib.jar"));
        jar.version = LegacyVersion.V1_7_10;
        LegacyMixinConfigs.apply(jar, files, nodes, h, dropped, classMap,
                LegacyModSet.of(id -> false, List.of(), null), null, new HashSet<>(), selected, side);
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (String c : jar.mixinConfigResources) out.put(c, new Gson().fromJson(new String(files.get(c), StandardCharsets.UTF_8), JsonObject.class));
        return out;
    }

    @Test
    void unreadableClassesDoNotAbortLateMixinDiscovery() {
        var writer = new ClassWriter(0);
        writer.visit(0xffff, ACC_PUBLIC, "lib/NewerClass", null, "java/lang/Object", null);
        writer.visitEnd();
        var notes = new ArrayList<String>();
        assertTrue(LateMixinQueue1710.select(Map.of("lib/NewerClass", writer.toByteArray()), () -> {
            throw new AssertionError("No callback should have been selected");
        }, "CLIENT", notes).isEmpty());
        assertTrue(notes.isEmpty());
    }

    @Test
    void callbacksResolveHelpersFromTheSharedLoader(@TempDir Path temp) throws Exception {
        String callback = Type.getInternalName(SharedCallback.class);
        byte[] original;
        try (var in = getClass().getResourceAsStream("/" + callback + ".class")) {
            var writer = new ClassWriter(0);
            new ClassReader(in).accept(new ClassRemapper(writer, new SimpleRemapper(Type.getInternalName(LateMixinQueue1710.Loader.class),
                    "com/gtnewhorizon/gtnhmixins/ILateMixinLoader")), 0);
            original = writer.toByteArray();
        }
        var classes = Map.of(callback, original);
        var notes = new ArrayList<String>();
        assertTrue(LateMixinQueue1710.select(classes, Set::of, "CLIENT", notes).isEmpty());
        assertTrue(notes.getFirst().contains(SharedHelper.class.getSimpleName()));
        notes.clear();

        String helper = Type.getInternalName(SharedHelper.class) + ".class";
        Path lib = temp.resolve("helper.jar");
        try (var zip = new ZipOutputStream(Files.newOutputStream(lib)); var in = getClass().getResourceAsStream("/" + helper)) {
            zip.putNextEntry(new ZipEntry(helper));
            in.transferTo(zip);
        }
        var jar = new LegacyJar(lib);
        jar.version = LegacyVersion.V1_7_10;
        Path cache = Files.createDirectory(temp.resolve("cache"));
        assertNull(LegacyCoreModTransformers.load(List.of(jar), cache, temp, "CLIENT", null, jar.version).lateMixinLibraries());
        assertNull(LegacyCoreModTransformers.load(List.of(), cache, temp, "CLIENT", null, jar.version,
                null, false, name -> true, null, Set.of()).lateMixinLibraries());
        var staged = LegacyCoreModTransformers.load(List.of(jar), cache, temp, "CLIENT", null, jar.version,
                null, false, name -> true, null, Set.of());
        assertTrue(staged.isEmpty());
        assertEquals(Map.of("mixins.lib.late.json", List.of("Selected")),
                LateMixinQueue1710.select(classes, Set::of, "CLIENT", notes, staged::lateMixinLibraries));
        assertTrue(notes.isEmpty());
    }

    public static class SharedCallback implements LateMixinQueue1710.Loader {
        public String getMixinConfig() { return "mixins.lib.late.json"; }
        public List<String> getMixins(Set<String> mods) { return SharedHelper.mixins(); }
    }

    public static class SharedHelper {
        public static List<String> mixins() { return List.of("Selected"); }
    }

    @Test
    void aLateLoaderCanSelectAMixinOnAnotherMod() {
        type("other/Target", ACC_PUBLIC);
        mixin("lib/mixins/Selected", "other/Target", null);
        mixin("lib/mixins/Unselected", "other/Target", null);
        String config = "mixins.lib.late.json";
        var dropped = new HashSet<String>();
        assertTrue(applied(dropped, config).isEmpty());
        assertTrue(applied(dropped, Map.of(config, List.of()), config).isEmpty());
        var translated = applied(dropped, Map.of(config, List.of("Selected")), config);
        assertEquals("[\"Selected\"]", translated.values().iterator().next().get("mixins").toString());
    }

    @Test
    void onlyCommonAndActiveSideEntriesDeduplicateCallbackSelections() {
        type("other/Target", ACC_PUBLIC);
        for (String mixin : List.of("Common", "Client", "Server")) mixin("lib/mixins/" + mixin, "other/Target", null);
        String config = "mixins.lib.late.json";
        byte[] json = "{\"package\":\"lib.mixins\",\"mixins\":[\"Common\"],\"client\":[\"Client\"],\"server\":[\"Server\"]}".getBytes(StandardCharsets.UTF_8);
        for (String side : List.of("CLIENT", "SERVER")) {
            var translated = applied(new HashSet<>(), Map.of(config, List.of("Common", "Client", "Server")),
                    java.util.function.UnaryOperator.identity(), new LinkedHashMap<>(Map.of(config, json)), side);
            var out = translated.values().iterator().next();
            assertEquals("CLIENT".equals(side) ? "[\"Common\",\"Server\"]" : "[\"Common\",\"Client\"]", out.get("mixins").toString());
            assertEquals("[\"Client\"]", out.get("client").toString());
            assertEquals("[\"Server\"]", out.get("server").toString());
        }
    }

    @Test
    void callbackNamesRelocateTheMixinPackage() {
        type("other/Target", ACC_PUBLIC);
        mixin("relocated/lib/mixins/Selected", "other/Target", null);
        String config = "mixins.lib.late.json";
        var translated = applied(new HashSet<>(), Map.of(config, List.of("Selected")),
                name -> name.startsWith("lib/mixins/") ? "relocated/" + name : name, config);
        var json = translated.values().iterator().next();
        assertEquals("relocated.lib.mixins", json.get("package").getAsString());
        assertEquals("[\"Selected\"]", json.get("mixins").toString());
    }

    @Test
    void theInterfacesOfMixinsOnTheGameAreAdded() {
        ClassNode draw = mixin("lib/mixins/MixinTessellator", TESSELLATOR, "lib/Compiling"), skull = mixin("lib/mixins/MixinSkull", SKULL, "lib/Rotating");
        ClassNode only = mixin("lib/mixins/MixinDraw", TESSELLATOR, null);
        Set<String> dropped = new HashSet<>();
        var configs = applied(dropped, "mixins.lib.early.json");
        assertEquals(1, configs.size());
        JsonObject config = configs.values().iterator().next();
        assertEquals("[\"MixinTessellator\"]", config.get("client").toString(), "a dedicated server does not apply it");
        assertEquals("[\"MixinSkull\"]", config.get("mixins").toString());
        for (ClassNode n : List.of(draw, skull)) {
            assertTrue(n.methods.stream().anyMatch(m -> m.name.equals("lib$is")));
            assertFalse(n.methods.stream().anyMatch(m -> m.name.equals("change")), "the change to the game's code stays out");
        }
        assertTrue(dropped.contains(only.name.replace('/', '.')), "reported as not applied");
    }

    @Test
    void emptyArraysStillAllowCodeListedMixins() {
        mixin("lib/mixins/MixinSkull", SKULL, "lib/Rotating");
        var configs = applied(new HashSet<>(), """
                {"package":"lib.mixins","mixins":[],"client":[],"server":[]}
                """, new String[] {"mixins.lib.early.json"});
        assertEquals(1, configs.size());
        assertEquals("[\"MixinSkull\"]", configs.values().iterator().next().get("mixins").toString());
    }

    @Test
    void aMixinOnAModsClassIsTheModsOwnChoice() {
        type("other/Machine", 0);
        mixin("lib/mixins/MixinMachine", "other/Machine", "lib/Compiling");
        Set<String> dropped = new HashSet<>();
        assertTrue(applied(dropped, "mixins.lib.late.json").isEmpty());
        assertTrue(dropped.isEmpty());
    }

    @Test
    void inferredConfigsDoNotClaimCallbackMixins() {
        mixin("lib/mixins/MixinSkull", SKULL, "lib/Compiling");
        String late = "mixins.lib.late.json";
        var translated = applied(new HashSet<>(), Map.of(late, List.of("MixinSkull", "MixinSkull")), "mixins.lib.early.json", late);
        assertEquals(1, translated.size());
        assertTrue(translated.keySet().iterator().next().endsWith(late));
        assertEquals("[\"MixinSkull\"]", translated.values().iterator().next().get("mixins").toString());
    }

    @Test
    void twoConfigsOfOnePackageListAMixinOnce() {
        mixin("lib/mixins/MixinSkull", SKULL, "lib/Rotating");
        assertEquals(1, applied(new HashSet<>(), "mixins.lib.early.json", "mixins.lib.late.json").size());
    }
}
