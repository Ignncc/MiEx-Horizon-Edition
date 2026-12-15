package nl.bramstout.mcworldexporter.horizon;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Read-only preflight. Reads Horizon's root siblings of Data, never writes a world or opens a region. */
public final class HorizonWorld {
    private HorizonWorld() {}
    private final Map<String, String> mods = new TreeMap<>();
    private final Set<String> namespaces = new TreeSet<>();
    private String commit = "";
    private int remaining = 500000;

    public static String unsupported(Path folder) {
        if (Files.exists(folder.resolve(".chunk-convert-world")))
            return "Horizon reports an unfinished world conversion. This world was not opened.";
        if (Files.isRegularFile(folder.resolve("level.horizon.dat")))
            return "Native Horizon storage detected (level.horizon.dat). Beta 0.1.1 cannot read native regions.";
        return null;
    }

    public static String check(Path folder, Collection<Hmod> active) throws IOException {
        String reason = unsupported(folder);
        if (reason != null) return reason;
        var level = folder.resolve("level.dat");
        if (!Files.isRegularFile(level) || Files.size(level)>16*1024*1024)
            throw new IOException("Missing or oversized level.dat");
        var data = new HorizonWorld();
        try (var f = Files.newInputStream(level); var gzip = new GZIPInputStream(f)) {
            var bytes = gzip.readNBytes(16*1024*1024+1);
            if (bytes.length > 16*1024*1024) throw new IOException("World metadata exceeds 16 MiB");
            try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
                if (in.readUnsignedByte()!=10) throw new IOException("Expected a level.dat compound");
                in.readUTF();
                data.read(in,10,"",0,null);
            }
        }
        var lines = new ArrayList<String>();
        if (!data.commit.isBlank()) lines.add("Horizon build: " + data.commit);
        if (data.mods.isEmpty() && data.namespaces.isEmpty()) lines.add("No saved mod records found in level.dat.");
        for (var entry : data.mods.entrySet()) {
            var same = active.stream().filter(m -> m.id().equals(entry.getKey())).toList();
            String status = same.isEmpty() ? "Missing" : same.size()>1 ? "Conflict" :
                    entry.getValue().isEmpty() || same.getFirst().version().equals(entry.getValue())
                    ? "Present" : "Different version (active " + same.getFirst().version() + ")";
            lines.add(status + "   " + entry.getKey() + " " + entry.getValue());
        }
        for (String ns : data.namespaces) {
            long count = active.stream().filter(m -> m.namespaces().contains(ns)).count();
            lines.add("Block namespace " + ns + "   " + (count == 1 ? "present" : count == 0 ? "missing" : "conflict"));
        }
        lines.add("Metadata only. No chunk or export validation.");
        return String.join("\n", lines);
    }

    /** Skip unrelated NBT payloads, including arrays, without allocating from untrusted lengths. */
    private void read(DataInputStream in, int type, String key, int depth, Map<String,String> entry) throws IOException {
        if (--remaining<0 || depth>64) throw new IOException("NBT complexity limit");
        switch (type) {
            case 1 -> in.skipNBytes(1);
            case 2 -> in.skipNBytes(2);
            case 3,5 -> in.skipNBytes(4);
            case 4,6 -> in.skipNBytes(8);
            case 7,11,12 -> {
                int size = in.readInt();
                if (size<0) throw new IOException("Negative NBT length");
                in.skipNBytes(size * (type==7 ? 1L : type==11 ? 4L : 8L));
            }
            case 8 -> {
                String s = in.readUTF();
                if (s.length()>256 || s.chars().anyMatch(Character::isISOControl)) return;
                switch (key) {
                    case "horizon/BlockNamespaces" -> namespaces.add(s);
                    case "horizon/LastSavedCommit" -> commit = s;
                    case "ModId","ModVersion" -> { if (entry != null) entry.put(key,s); }
                }
            }
            case 9 -> {
                int child = in.readUnsignedByte(), size = in.readInt();
                if (size<0 || size>remaining) throw new IOException("Invalid NBT list size");
                boolean records = key.equals("horizon/ContentModList") || key.equals("fml/LoadingModList");
                for (int i=0;i<size;i++) {
                    var record = records ? new HashMap<String,String>() : null;
                    read(in,child,key,depth+1,record);
                    if (record!=null && record.containsKey("ModId"))
                        mods.put(record.get("ModId"),record.getOrDefault("ModVersion",""));
                }
            }
            case 10 -> {
                int child;
                while ((child = in.readUnsignedByte()) != 0) {
                    String name = in.readUTF();
                    String sub = depth==0 || entry!=null ? name :
                            depth==1 && (key.equals("horizon") || key.equals("fml")) ? key+"/"+name : "-";
                    read(in,child,sub,depth+1,entry);
                }
            }
            default -> throw new IOException("Unknown NBT type " + type);
        }
    }
}
