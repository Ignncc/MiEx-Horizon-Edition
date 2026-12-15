package nl.bramstout.mcworldexporter.horizon;

import java.nio.file.Path;
import java.util.*;

/** A static inventory. No live game classes, archive handles or decoded textures are retained. */
public record Hmod(Path file, String id, String name, String version, String api,
                   Set<String> namespaces, Map<Kind,Set<String>> resources, List<String> warnings, Preview preview) {
    public record Preview(String id, java.awt.image.BufferedImage image) {}
    public enum Kind {
        BLOCK("Blocks"), STATE("Blockstates"), MODEL("Models"), TEXTURE("Textures"),
        ENTITY("Entities"), ITEM("Items"), ITEM_MODEL("Item models");
        public final String label;
        Kind(String label) { this.label = label; }
    }
    public Set<String> ids(Kind type) { return resources.getOrDefault(type, Set.of()); }
    public int count(Kind type) { return ids(type).size(); }

    public String summary() {
        return "%s %s [%s]  ·  %d blocks  ·  %d models  ·  %d textures  ·  %d entities"
            .formatted(name, version, id, count(Kind.BLOCK), count(Kind.MODEL), count(Kind.TEXTURE), count(Kind.ENTITY));
    }

    /** Horizon forbids shared namespaces, even if the two archives contain disjoint files. */
    public static List<String> conflicts(Collection<Hmod> enabled) {
        var owners = new HashMap<String,Path>();
        var results = new ArrayList<String>();
        for (var mod : enabled) {
            for (var key : mod.namespaces) conflict(owners, results, "namespace " + key, mod.file);
            for (var kind : Kind.values()) for (String id : mod.ids(kind))
                conflict(owners, results, kind.label + " " + id, mod.file);
        }
        return results;
    }
    private static void conflict(Map<String,Path> owners, List<String> results, String key, Path path) {
        Path first = owners.putIfAbsent(key, path);
        if (first != null && !first.equals(path) && results.size() < 100)
            results.add("Conflict: " + key + " (" + first.getFileName() + " / " + path.getFileName() + ")");
    }
}
