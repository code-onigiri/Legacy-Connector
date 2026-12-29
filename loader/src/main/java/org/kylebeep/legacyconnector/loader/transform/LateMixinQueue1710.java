package org.kylebeep.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

/** Asks the GTNH late-loader callbacks before mixin configs are registered with the host. */
public final class LateMixinQueue1710 {
    private static final String API = "com/gtnewhorizon/gtnhmixins/ILateMixinLoader";
    private static final String FML = "cpw/mods/fml/relauncher/";
    private static final String SELF = LateMixinQueue1710.class.getName().replace('.', '/');
    private static final Map<String, String> TYPES = Map.of(API, SELF + "$Loader",
            FML + "FMLLaunchHandler", SELF + "$Launch", FML + "Side", SELF + "$Side");
    private static final ThreadLocal<Side> SIDE = new ThreadLocal<>();

    private LateMixinQueue1710() {}

    static Map<String, List<String>> select(Map<String, byte[]> classes, Supplier<Set<String>> mods, String side, List<String> notes) {
        return select(classes, mods, side, notes, () -> null);
    }

    static Map<String, List<String>> select(Map<String, byte[]> classes, Supplier<Set<String>> mods, String side,
            List<String> notes, Supplier<ClassLoader> shared) {
        Map<String, List<String>> configs = new java.util.LinkedHashMap<>();
        ClassLoader loader = new ClassLoader(ClassLoader.getPlatformClassLoader()) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                if (name.equals(Loader.class.getName())) return Loader.class;
                if (name.equals(Launch.class.getName())) return Launch.class;
                if (name.equals(Side.class.getName())) return Side.class;
                byte[] original = classes.get(name.replace('.', '/'));
                if (original == null) {
                    ClassLoader fallback = shared.get();
                    if (fallback != null) return Class.forName(name, false, fallback);
                    throw new ClassNotFoundException(name);
                }
                ClassWriter writer = new ClassWriter(0);
                new ClassReader(original).accept(new ClassRemapper(writer, new SimpleRemapper(TYPES)), 0);
                byte[] translated = writer.toByteArray();
                return defineClass(name, translated, 0, translated.length);
            }
        };
        SIDE.set("SERVER".equals(side) ? Side.SERVER : Side.CLIENT);
        try {
            Set<String> loaded = null;
            for (var entry : classes.entrySet()) {
                ClassReader header;
                try {
                    header = new ClassReader(entry.getValue());
                } catch (IllegalArgumentException | IndexOutOfBoundsException unreadable) {
                    continue;
                }
                if ((header.getAccess() & (Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT)) != 0
                        || !List.of(header.getInterfaces()).contains(API)) continue;
                try {
                    Loader callback = (Loader) Class.forName(entry.getKey().replace('/', '.'), true, loader).getConstructor().newInstance();
                    String config = callback.getMixinConfig();
                    if (loaded == null) loaded = mods.get();
                    var selected = List.copyOf(callback.getMixins(loaded));
                    configs.computeIfAbsent(config, unused -> new ArrayList<>()).addAll(selected);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    notes.add("Could not ask late mixin loader " + entry.getKey().replace('/', '.') + ": " + e);
                }
            }
        } finally {
            SIDE.remove();
        }
        return configs;
    }

    public interface Loader {
        String getMixinConfig();
        List<String> getMixins(Set<String> loadedMods);
    }

    public static final class Launch {
        private Launch() {}

        public static Side side() { return SIDE.get(); }
    }

    public enum Side {
        CLIENT, SERVER;

        public boolean isClient() { return this == CLIENT; }
        public boolean isServer() { return this == SERVER; }
    }
}
