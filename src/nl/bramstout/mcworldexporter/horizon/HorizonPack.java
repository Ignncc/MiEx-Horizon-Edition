package nl.bramstout.mcworldexporter.horizon;

import static nl.bramstout.mcworldexporter.horizon.Hmod.Kind.*;
import com.google.gson.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import nl.bramstout.mcworldexporter.FileUtil;
import nl.bramstout.mcworldexporter.export.Exporter;
import nl.bramstout.mcworldexporter.resourcepack.*;
import nl.bramstout.mcworldexporter.resourcepack.java.ResourcePackJavaEdition;

/** One immutable Java pack per visual selection. Old USD files still need the old textures. */
final class HorizonPack implements HmodScanner.AssetSink {
    private static final String MARKER = ".miex-horizon";
    private final Path stage;
    private final Map<String,String> parents = new HashMap<>();
    private final Set<String> textureNamespaces = new TreeSet<>();
    private final SortedMap<String,String> hashes = new TreeMap<>();
    private long budget = 256L * 1024 * 1024;
    private int states;

    private HorizonPack(Path stage) { this.stage = stage; }

    // Called on MiEx's serial background worker while the dialog owns the window.
    static String apply(List<Hmod> selection) throws IOException {
        if (Exporter.isExporting() || ResourcePacks.isLoading.get())
            throw new IOException("Wait for the current export or resource pack load to finish.");
        Path folder = prepare(Path.of(FileUtil.getResourcePackDir()), selection);
        List<ResourcePack> previous = List.copyOf(ResourcePacks.getActiveResourcePacks());
        var next = new ArrayList<ResourcePack>();
        if (folder != null) {
            ResourcePack pack = ResourcePacks.getResourcePack(folder.getFileName().toString());
            if (pack == null) {
                pack = new ResourcePackJavaEdition(folder.toFile());
                ResourcePacks.getResourcePacks().add(pack);
            }
            next.add(pack);
        }
        for (ResourcePack pack : previous)
            if (!managed(pack)) next.add(pack);
        try {
            ResourcePacks.setActiveResourcePacks(next);
            if (folder != null && !ResourcePacks.getActiveResourcePacks().contains(next.getFirst()))
                throw new IOException("MiEx did not activate " + folder.getFileName());
        } catch (RuntimeException | IOException ex) {
            ResourcePacks.setActiveResourcePacks(previous);
            throw ex;
        }
        return folder == null ? "Horizon resources disabled." :
                "Active pack: " + folder.getFileName() + "\nExport again to a new USD file.";
    }

    private static boolean managed(ResourcePack pack) {
        return pack.getUUID().matches("Horizon_[0-9a-f]{20}") &&
                Files.isRegularFile(pack.getFolder().toPath().resolve(MARKER), LinkOption.NOFOLLOW_LINKS);
    }

    static Path prepare(Path root, List<Hmod> selection) throws IOException {
        if (selection.isEmpty()) return null;
        var conflicts = Hmod.conflicts(selection);
        if (!conflicts.isEmpty()) throw new IOException(conflicts.getFirst());
        root = root.toRealPath();
        Path stage = Files.createTempDirectory(root, ".horizon-pending-");
        try {
            HorizonPack builder = new HorizonPack(stage);
            for (Hmod expected : selection) {
                Hmod current = HmodScanner.scan(expected.file(), builder);
                if (!current.namespaces().equals(expected.namespaces()) || !current.id().equals(expected.id())
                        || !current.resources().equals(expected.resources()) || !current.version().equals(expected.version()))
                    throw new IOException(expected.id() + " changed. Reload your mods first.");
            }
            if (builder.states == 0) throw new IOException("No static blockstates found in the enabled mods.");
            checkChains(builder.parents);
            builder.writePreviewSurface();
            return builder.publish(root);
        } finally {
            if (Files.exists(stage, LinkOption.NOFOLLOW_LINKS)) {
                try (var paths = Files.walk(stage)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
        }
    }

    @Override public void accept(Hmod.Kind kind, String path, String id, byte[] data) throws IOException {
        if ((budget -= data.length) < 0 || hashes.size() >= 80000)
            throw new IOException("Selection exceeds 256 MiB or 80,000 resources.");
        safeId(id);
        Path file = stage.resolve(path).normalize();
        if (!file.startsWith(stage)) throw new IOException("Invalid path: " + path);
        if (kind == TEXTURE) {
            textureNamespaces.add(id.substring(0,id.indexOf(':')));
            var header = ByteBuffer.wrap(data);
            if (header.getInt(16)>4096 || header.getInt(20)>4096)
                throw new IOException(path + ": PNG larger than 4096 pixels per side.");
        } else {
            var json = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
            if (kind == STATE) {
                validateState(id, json);
                states++;
            }
            if (kind == MODEL) {
                if (json.has("parent")) {
                    String parent = reference(id, json.get("parent"));
                    parents.put(id, parent.contains(":") ? parent : "minecraft:" + parent);
                }
                if (json.has("textures")) {
                    var aliases = new HashMap<String,String>();
                    for (var e : json.getAsJsonObject("textures").entrySet()) {
                        JsonElement value = e.getValue();
                        if (value.isJsonObject()) value = value.getAsJsonObject().get("sprite");
                        String target = reference(id, value);
                        String key = e.getKey().startsWith("#") ? e.getKey() : "#" + e.getKey();
                        if (target.startsWith("#")) aliases.put(key, target);
                    }
                    checkChains(aliases);
                }
            }
        }
        Files.createDirectories(file.getParent());
        Files.write(file, data, StandardOpenOption.CREATE_NEW);
        hashes.put(path, hash(data));
    }

    // The default MaterialX-only surface can leave an empty Blender material on USD import.
    // Use MiEx's own Preview Surface template for the imported namespaces only.
    private void writePreviewSurface() throws IOException {
        if (textureNamespaces.isEmpty()) return;
        String bundled = "/default_data/UsdPreviewSurface/materials/minecraft/templates/base.json";
        JsonObject template;
        try (var stream = HorizonPack.class.getResourceAsStream(bundled)) {
            if (stream == null) throw new IOException("Missing bundled USD Preview Surface template");
            template = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        var selection = new JsonArray();
        for (String ns : textureNamespaces) selection.add(ns + ":*");
        template.add("selection",selection);
        String path = "materials/minecraft/templates/horizon.json";
        Path file = stage.resolve(path);
        byte[] data = template.toString().getBytes(StandardCharsets.UTF_8);
        Files.createDirectories(file.getParent());
        Files.write(file,data,StandardOpenOption.CREATE_NEW);
        hashes.put(path, hash(data));
    }

    private static void safeId(String id) throws IOException {
        if (id.length() > 512 || !id.matches("#?(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+"))
            throw new IOException("Invalid resource reference: " + id);
        for (String part : id.replace("#","").split("[:/]",-1))
            if (part.isEmpty() || part.endsWith(".") || part.matches("(?:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\\..*)?"))
                throw new IOException("Unsafe resource reference: " + id);
    }

    private static String reference(String id, JsonElement value) throws IOException {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IOException(id + ": expected a resource reference string");
        String name = value.getAsString();
        safeId(name);
        return name;
    }

    private static void validateState(String id, JsonObject state) throws IOException {
        if (state.has("variants") && state.get("variants").isJsonObject() && state.getAsJsonObject("variants").size()>0) {
            for (var variant : state.getAsJsonObject("variants").entrySet()) validateChoice(id, variant.getValue());
        } else if (!state.has("variants") && state.has("multipart") && state.get("multipart").isJsonArray()
                && !state.getAsJsonArray("multipart").isEmpty()) {
            for (var part : state.getAsJsonArray("multipart")) {
                if (!part.isJsonObject()) throw new IOException(id + ": invalid multipart entry");
                validateChoice(id, part.getAsJsonObject().get("apply"));
            }
        } else throw new IOException(id + ": unsupported or empty blockstate");
        if (state.has("animation")) reference(id, state.get("animation"));
    }

    private static void validateChoice(String id, JsonElement choice) throws IOException {
        if (choice == null || choice.isJsonArray() && choice.getAsJsonArray().isEmpty())
            throw new IOException(id + ": missing model choice");
        Iterable<JsonElement> models = choice.isJsonArray() ? choice.getAsJsonArray() : List.of(choice);
        for (var model : models) {
            if (!model.isJsonObject()) throw new IOException(id + ": invalid model choice");
            reference(id, model.getAsJsonObject().get("model"));
        }
    }

    private static void checkChains(Map<String,String> graph) throws IOException {
        for (String start : graph.keySet()) {
            String node = start;
            for (int i=0; node!=null; i++) {
                if (i>64) throw new IOException("Cyclic or overly deep reference: " + start);
                node = graph.get(node);
            }
        }
    }

    private static String hash(byte[] data) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
        catch (NoSuchAlgorithmException ex) { throw new AssertionError(ex); }
    }

    private Path publish(Path root) throws IOException {
        StringBuilder manifest = new StringBuilder();
        hashes.forEach((key,digest) -> manifest.append(digest).append("  ").append(key).append('\n'));
        byte[] bytes = manifest.toString().getBytes(StandardCharsets.UTF_8);
        Files.write(stage.resolve(MARKER), bytes, StandardOpenOption.CREATE_NEW);
        Path target = root.resolve("Horizon_" + hash(bytes).substring(0,20));
        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return Files.move(stage, target);
        // Do not use a modified cache or overwrite user files.
        try (var existing = Files.walk(target)) {
            int count = 0;
            for (var file : existing.toList()) {
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) continue;
                Path expected = stage.resolve(target.relativize(file));
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !Files.isRegularFile(expected)
                        || Files.mismatch(expected,file) != -1)
                    throw new IOException("Modified Horizon pack: " + file);
                count++;
            }
            if (count != hashes.size()+1) throw new IOException("Incomplete Horizon pack: " + target);
        }
        return target;
    }
}
