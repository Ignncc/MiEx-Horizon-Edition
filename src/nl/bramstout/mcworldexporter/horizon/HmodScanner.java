package nl.bramstout.mcworldexporter.horizon;

import static nl.bramstout.mcworldexporter.horizon.Hmod.Kind.*;
import nl.bramstout.mcworldexporter.horizon.Hmod.Kind;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Reads a bounded subset of a Horizon content package. Only validated visual resources reach the optional sink.
 * A recognized file is not a guarantee that the game accepts the declaration.
 */
public final class HmodScanner {
    private static final int MIB = 1024 * 1024;
    private static final String MANIFEST = "horizon-mod.toml";
    private final EnumMap<Kind,Set<String>> index = new EnumMap<>(Kind.class);
    private final List<String> warnings = new ArrayList<>();
    private final Map<String,String> models = new TreeMap<>(), textures = new TreeMap<>();
    private final Set<String> invisible = new HashSet<>();
    private long budget = 96L * MIB;
    private int tokens;
    private HmodManifest meta;
    private Hmod.Preview preview;
    private int previewAttempts;

    private HmodScanner() {}
    interface AssetSink {
        void accept(Kind kind, String path, String id, byte[] data) throws IOException;
    }

    public static Hmod scan(Path file) throws IOException {
        return scan(file, null);
    }

    static Hmod scan(Path file, AssetSink sink) throws IOException {
        if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".hmod"))
            throw new IOException("Select a .hmod file");
        if (!Files.isRegularFile(file) || Files.size(file) > 128L*MIB)
            throw new IOException("Missing file or archive larger than 128 MiB");
        try (ZipFile zip = new ZipFile(file.toFile(), StandardCharsets.UTF_8)) {
            return new HmodScanner().inventory(file.toRealPath(), zip, sink);
        } catch (IllegalArgumentException ex) {
            throw new IOException("Malformed archive: " + ex.getMessage(), ex);
        }
    }

    private Hmod inventory(Path file, ZipFile zip, AssetSink sink) throws IOException {
        if (zip.size() > 16000) throw new IOException("More than 16000 archive entries");
        Set<String> paths = new HashSet<>();
        List<ZipEntry> entries = new ArrayList<>();
        long unpacked = 0;
        var iterator = zip.entries();
        while (iterator.hasMoreElements()) {
            ZipEntry entry = iterator.nextElement();
            String path = entry.getName();
            checkPath(path);
            if (!paths.add(path)) throw new IOException("Duplicate entry: " + path);
            if (entry.getSize() < 0 || entry.getSize() > 128L*MIB ||
                    (unpacked += entry.getSize()) > 384L*MIB)
                throw new IOException("Archive size limit reached at " + path);
            if (entry.isDirectory()) {
                if (entry.getSize() != 0) throw new IOException("Directory has data: " + path);
            } else entries.add(entry);
        }
        if (!paths.contains(MANIFEST)) throw new IOException("Missing horizon-mod.toml at archive root");
        meta = HmodManifest.parse(utf8(bytes(zip, zip.getEntry(MANIFEST), 128*1024)));
        if (!meta.api().equals("0.2")) warn("Unverified Horizon API " + meta.api());
        if (paths.contains("mod.wasm") || paths.contains("Cargo.toml") || paths.contains("src/lib.rs"))
            warn("Code present. Rust and WASM were skipped. Runtime registrations are unknown.");
        for (ZipEntry entry : entries) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            String path = entry.getName();
            String[] parts = path.split("/", 3);
            if (parts.length < 3) continue;
            String namespace = parts[1], suffix = parts[2];
            Kind kind = kind(parts[0],suffix);
            if (kind == null) continue;
            if (!meta.namespaces().contains(namespace)) {
                warn(path + ": undeclared namespace"); continue;
            }
            String id = namespace + ":" + suffix.substring(suffix.indexOf('/', suffix.startsWith("horizon/") ? 8 : 0)+1,
                suffix.length() - (kind == TEXTURE ? 4 : 5));
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) { warn(path + ": invalid identifier"); continue; }
            byte[] data;
            try {
                data = bytes(zip, entry, kind == TEXTURE ? 8*MIB : 2*MIB);
                if (kind == TEXTURE) {
                    checkPng(data);
                    if (sink == null && preview == null && previewAttempts++ < 8) preview = thumbnail(id, data);
                }
                else {
                    String json = utf8(data);
                    try (JsonReader reader = new JsonReader(new StringReader(json))) {
                        tokens = 0;
                        if (reader.peek() != JsonToken.BEGIN_OBJECT) throw new IOException("expected a JSON object");
                        var info = new Fields();
                        visit(reader, kind, "", 0, info);
                        if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("trailing JSON data");
                        if ((kind == BLOCK || kind == ENTITY || kind == ITEM) && !info.template)
                            throw new IOException("missing template");
                        if (kind == BLOCK && info.hidden) invisible.add(id);
                        for (String m : info.models) remember(models, m, path);
                        for (String t : info.textures) remember(textures, t, path);
                    }
                }
                index.computeIfAbsent(kind, k -> new TreeSet<>()).add(id);
            } catch (IOException | IllegalStateException | NumberFormatException ex) {
                if (sink != null && (kind == STATE || kind == MODEL || kind == TEXTURE))
                    throw new IOException(path + ": " + ex.getMessage(), ex);
                warn(path + ": " + ex.getMessage());
                continue;
            }
            if (sink != null && (kind == STATE || kind == MODEL || kind == TEXTURE))
                sink.accept(kind, path, id, data);
        }
        for (String id : index.getOrDefault(BLOCK, Set.of()))
            if (!invisible.contains(id) && !index.getOrDefault(STATE, Set.of()).contains(id))
                warn(id + ": no static blockstate in this archive");
        checkReferences(models, MODEL);
        checkReferences(textures, TEXTURE);
        index.replaceAll((k,v) -> Collections.unmodifiableSet(v));
        return new Hmod(file, meta.id(), meta.name(), meta.version(), meta.api(), meta.namespaces(),
                        Collections.unmodifiableMap(index), List.copyOf(warnings), preview);
    }

    private static void checkPath(String name) throws IOException {
        if (name.isEmpty() || name.length()>512 || name.startsWith("/") || name.contains("\\")
                || name.contains(":") || name.contains("//") || name.chars().anyMatch(Character::isISOControl))
            throw new IOException("Unsafe ZIP path");
        for (String part : name.split("/"))
            if (part.equals("..") || part.equals(".")) throw new IOException("Unsafe path: " + name);
    }

    private static Kind kind(String group, String suffix) {
        if (group.equals("assets")) {
            if (suffix.startsWith("textures/") && suffix.endsWith(".png")) return TEXTURE;
            if (!suffix.endsWith(".json")) return null;
            if (suffix.startsWith("blockstates/")) return STATE;
            if (suffix.startsWith("models/")) return MODEL;
            if (suffix.startsWith("items/")) return ITEM_MODEL;
        }
        if (group.equals("data") && suffix.endsWith(".json")) {
            if (suffix.startsWith("horizon/block/")) return BLOCK;
            if (suffix.startsWith("horizon/entity_type/")) return ENTITY;
            if (suffix.startsWith("horizon/item/")) return ITEM;
        }
        return null;
    }

    private byte[] bytes(ZipFile zip, ZipEntry e, int max) throws IOException {
        long size = e.getSize();
        if (size > max) throw new IOException("resource exceeds " + max + " bytes");
        if ((budget -= size+1) < 0) throw new IOException("96 MiB read budget exceeded");
        try (InputStream stream = zip.getInputStream(e)) {
            byte[] data = stream.readNBytes((int)size+1);
            CRC32 crc = new CRC32();
            crc.update(data);
            if (data.length != size || crc.getValue()!=e.getCrc()) throw new IOException("size or CRC mismatch");
            return data;
        }
    }

    private static String utf8(byte[] data) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
    }

    /** Check the PNG envelope without decompressing arbitrary pixel data. */
    private static void checkPng(byte[] data) throws IOException {
        var b = ByteBuffer.wrap(data);
        if (data.length < 57 || b.getLong()!=0x89504e470d0a1a0aL || b.getInt(8)!=13 ||
                b.getInt(12)!=0x49484452 || b.getInt(16)<=0 || b.getInt(20)<=0)
            throw new IOException("invalid PNG header");
        boolean image = false;
        int count = 0;
        while (b.remaining() >= 12 && ++count < 20000) {
            int length = b.getInt(), type = b.getInt();
            if (length < 0 || length > b.remaining()-4) break;
            CRC32 crc = new CRC32();
            crc.update(data, b.position()-4, length+4);
            b.position(b.position()+length);
            if ((int)crc.getValue()!=b.getInt()) throw new IOException("PNG chunk CRC mismatch");
            if (type == 0x49444154 && length > 0) image = true;
            if (type == 0x49454e44 && length == 0 && image && !b.hasRemaining()) return;
        }
        throw new IOException("incomplete PNG");
    }

    // Decode one small preview in memory. Drop ancillary text, profiles and other metadata.
    private static Hmod.Preview thumbnail(String id, byte[] data) {
        var b = ByteBuffer.wrap(data);
        if (data.length > 512*1024 || b.getInt(16)>512 || b.getInt(20)>512) return null;
        var clean = new ByteArrayOutputStream();
        clean.write(data,0,8);
        b.position(8);
        while (b.hasRemaining()) {
            int offset=b.position(), length=b.getInt(), type=b.getInt();
            if (type==0x49484452 && offset!=8) return null;
            if (type==0x49484452 || type==0x504c5445 || type==0x74524e53 || type==0x49444154 || type==0x49454e44)
                clean.write(data,offset,length+12);
            b.position(offset+length+12);
        }
        try (var in = new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(clean.toByteArray()))) {
            var readers = javax.imageio.ImageIO.getImageReadersByFormatName("png");
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                reader.setInput(in,true,true);
                var raw=reader.read(0);
                var mini=new java.awt.image.BufferedImage(72,72,java.awt.image.BufferedImage.TYPE_INT_ARGB);
                var g=mini.createGraphics();
                try {
                    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                            java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    double scale=72.0/Math.max(raw.getWidth(),raw.getHeight());
                    int w=Math.max(1,(int)(raw.getWidth()*scale)), h=Math.max(1,(int)(raw.getHeight()*scale));
                    g.drawImage(raw,(72-w)/2,(72-h)/2,w,h,null);
                } finally { g.dispose(); }
                return new Hmod.Preview(id,mini);
            } finally { reader.dispose(); }
        } catch (IOException | RuntimeException ignored) { return null; }
    }

    private static final class Fields {
        boolean template, hidden;
        Set<String> models = new HashSet<>(), textures = new HashSet<>();
    }
    private void visit(JsonReader in, Kind kind, String key, int depth, Fields info) throws IOException {
        if (depth > 64 || ++tokens > 100000) throw new IOException("JSON complexity limit");
        switch (in.peek()) {
            case BEGIN_ARRAY -> {
                in.beginArray();
                while (in.hasNext()) visit(in, kind, key, depth+1, info);
                in.endArray();
            }
            case BEGIN_OBJECT -> {
                in.beginObject();
                while (in.hasNext()) {
                    String name = in.nextName();
                    visit(in, kind, depth == 1 && key.equals("textures") ? "#texture" : name, depth+1, info);
                }
                in.endObject();
            }
            case STRING -> {
                String value = in.nextString();
                if (key.equals("template") && depth == 1 && !value.isBlank()) info.template = true;
                if (key.equals("render_shape") && value.equals("INVISIBLE")) info.hidden = true;
                if ((kind == STATE || kind == ITEM_MODEL) && key.equals("model")
                        || kind == MODEL && key.equals("parent") && depth == 1) info.models.add(value);
                if (kind == MODEL && key.equals("#texture") && !value.startsWith("#")) info.textures.add(value);
            }
            case BOOLEAN, NUMBER, NULL -> in.skipValue();
            default -> throw new IOException("invalid JSON");
        }
    }
    private void remember(Map<String,String> refs, String key, String path) {
        if (key.length() <= 512 && refs.size() < 32000) refs.putIfAbsent(key,path);
        else warn(path + ": reference limit reached");
    }
    private void checkReferences(Map<String,String> refs, Kind kind) {
        refs.forEach((ref,path) -> {
            int colon = ref.indexOf(':');
            if (colon > 0 && meta.namespaces().contains(ref.substring(0,colon))
                    && !index.getOrDefault(kind,Set.of()).contains(ref))
                warn(path + ": missing " + kind.label.toLowerCase(Locale.ROOT) + " reference " + ref);
        });
    }
    private void warn(String msg) {
        if (warnings.size() < 100) warnings.add(msg.substring(0,Math.min(msg.length(),800)));
        else if (warnings.size()==100) warnings.add("Additional warnings omitted.");
    }
}
