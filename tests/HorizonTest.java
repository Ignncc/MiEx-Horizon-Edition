import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import nl.bramstout.mcworldexporter.horizon.*;
import nl.bramstout.mcworldexporter.world.anvil.WorldAnvil;
import static nl.bramstout.mcworldexporter.horizon.Hmod.Kind.*;

public final class HorizonTest {
    private static int assertions;
    private static final String HEADER = """
        id = "studio"
        name = "Studio #1" # comment
        version = "0.1.0"
        api = "0.2"
        capabilities = ["registries"]
        namespaces = [
            "decor", # secondary namespace
        ]
        """;
    private static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        assertions++;
    }
    private static Path make(Path file, Map<String,?> content) throws Exception {
        try (var z = new ZipOutputStream(Files.newOutputStream(file))) {
            for (var e : content.entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey()));
                z.write(e.getValue() instanceof byte[] b ? b : e.getValue().toString().getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        return file;
    }
    private static void reject(Path file, String msg) {
        try { HmodScanner.scan(file); throw new AssertionError(msg); }
        catch (IOException expected) { assertions++; }
    }
    private static void world(Path path, boolean withMods) throws IOException {
        Files.createDirectories(path.resolve("dimensions/minecraft/overworld/region"));
        try (var d = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(path.resolve("level.dat"))))) {
            d.writeByte(10); d.writeUTF("");
            d.writeByte(10); d.writeUTF("Data");
            d.writeByte(3); d.writeUTF("DataVersion"); d.writeInt(5023);
            d.writeByte(0);
            if (withMods) {
                for (String k : List.of("horizon","fml")) {
                    boolean content = k.equals("horizon");
                    d.writeByte(10); d.writeUTF(k);
                    d.writeByte(9); d.writeUTF(content ? "ContentModList" : "LoadingModList");
                    d.writeByte(10); d.writeInt(1);
                    d.writeByte(8); d.writeUTF("ModId"); d.writeUTF(content ? "studio" : "other");
                    d.writeByte(8); d.writeUTF("ModVersion"); d.writeUTF("0.1.0");
                    d.writeByte(0);
                    if (content) {
                        d.writeByte(9); d.writeUTF("BlockNamespaces"); d.writeByte(8);
                        d.writeInt(2); d.writeUTF("decor"); d.writeUTF("missing_ns");
                    }
                    d.writeByte(0);
                }
            }
            d.writeByte(0);
        }
    }

    public static void main(String[] args) throws Exception {
        var root = Path.of(args[0]);
        var demo = HmodScanner.scan(root.resolve("midnight_demo.hmod"));
        check(demo.ids(BLOCK).equals(Set.of("midnight_demo:lamp","midnight_demo:tile")) &&
              demo.count(MODEL)==2 && demo.count(TEXTURE)==1 && demo.warnings().isEmpty(), "two blocks share one texture");
        var header = "horizon-mod.toml";
        var png = new ByteArrayOutputStream();
        var img = new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        for (int x=0;x<16;x++) for (int y=0;y<16;y++)
            img.setRGB(x,y, (x+y)%4==0 ? 0xff83b4ff : 0xff3266ba);
        ImageIO.write(img,"png",png);
        Map<String,Object> data = new TreeMap<>();
        data.put(header,HEADER);
        data.put("data/decor/horizon/block/chair.json","{\"template\":\"minecraft:oak_planks\"}");
        data.put("assets/decor/blockstates/chair.json","{\"variants\":{\"\":{\"model\":\"decor:block/chair\"}}}");
        data.put("assets/decor/models/block/chair.json","{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"decor:block/oak\"}}");
        data.put("assets/decor/textures/block/oak.png",png.toByteArray());
        data.put("data/studio/horizon/entity_type/ember.json","{\"template\":\"minecraft:snowball\",\"item\":\"studio:ember\"}");
        data.put("data/studio/horizon/item/ember.json","{\"template\":\"minecraft:snowball\"}");
        data.put("assets/studio/lang/en_us.json","{}");
        var sample = make(root.resolve("sample.hmod"),data);
        var mod = HmodScanner.scan(sample);
        check(mod.name().equals("Studio #1") && mod.id().equals("studio"), "root fields");
        check(mod.namespaces().equals(Set.of("studio","decor")),"namespaces");
        check(mod.ids(BLOCK).equals(Set.of("decor:chair")), "registry, not assets");
        check(mod.count(MODEL)==1 && mod.count(TEXTURE)==1 && mod.count(STATE)==1,"model chain");
        check(mod.preview()!=null && mod.preview().id().equals("decor:block/oak") && mod.preview().image().getWidth()==72, "bounded preview");
        check(mod.ids(ITEM).contains("studio:ember") && mod.ids(ENTITY).contains("studio:ember"),"distinct registries");
        check(mod.warnings().isEmpty(),"valid references: "+mod.warnings());
        var second = HmodScanner.scan(make(root.resolve("other.hmod"),data));
        check(Hmod.conflicts(List.of(mod,second)).stream().anyMatch(s->s.contains("Blocks decor:chair")),"duplicate ID");
        check(Hmod.conflicts(List.of(mod)).isEmpty(),"no conflict for one");
        var invalid = root.resolve("invalid.hmod");
        reject(make(invalid,Map.of("nested/"+header,HEADER)), "nested manifest");
        reject(make(invalid,Map.of(header,HEADER,"../escape","x")), "traversal");
        reject(make(invalid,Map.of(header,HEADER,"C:\\file","x")), "drive path");
        reject(make(invalid,Map.of(header,HEADER+"id='another'")), "duplicate id");
        reject(make(invalid,Map.of(header,HEADER.replace("studio","minecraft"))), "reserved id");
        reject(make(invalid,Map.of(header,new byte[140000])), "manifest limit");
        reject(Files.writeString(invalid,"not a zip"), "bad zip");
        var code = HmodScanner.scan(make(invalid,Map.of(header,HEADER+"[wasm]\nid='wrong'\n","mod.wasm",new byte[44])));
        check(code.count(BLOCK)==0 && code.warnings().size()==1 && code.id().equals("studio"),"no runtime execution");
        data.remove("assets/decor/models/block/chair.json");
        data.put("assets/studio/models/deep.json","{\"v\":"+"[".repeat(80)+"0"+"]".repeat(80)+"}");
        data.put("data/decor/horizon/block/bad.json","{bad");
        data.put("data/wrong/horizon/block/extra.json","{}");
        data.put("assets/decor/textures/block/bad.png",new byte[80]);
        data.put("assets/decor/models/too_large.json",new byte[2100000]);
        var bad = HmodScanner.scan(make(invalid,data));
        check(bad.count(MODEL)==0 && bad.count(BLOCK)==1 && bad.count(TEXTURE)==1,"skip malformed files");
        check(bad.warnings().size()==6,"explicit paths and missing model: "+bad.warnings());
        var testWorld = root.resolve("test-world");
        world(testWorld,true);
        String report = HorizonWorld.check(testWorld,List.of(mod));
        check(report.contains("Present   studio") && report.contains("Missing   other"),"saved mods: "+report);
        check(report.contains("decor   present") && report.contains("missing_ns   missing"),"saved namespaces");
        check(HorizonWorld.check(testWorld,List.of()).contains("Missing   studio"),"disabled mod");
        world(testWorld,false);
        check(HorizonWorld.check(testWorld,List.of()).startsWith("No saved"),"vanilla metadata");
        check(WorldAnvil.supportsWorld(testWorld.toFile()),"MiEx recognizes modern dimension layout");
        Files.createFile(testWorld.resolve("level.horizon.dat"));
        check(HorizonWorld.check(testWorld,List.of()).contains("Native Horizon"),"native world guard");
        Files.createFile(testWorld.resolve(".chunk-convert-world"));
        check(HorizonWorld.unsupported(testWorld).contains("unfinished"),"conversion guard");
        paint(root,root.resolve("midnight_demo.hmod"));
        System.out.println("Passed " + assertions + " assertions");
    }

    private static <T> T find(Container c,Class<T> type) {
        for (var child:c.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container sub) {
                T result=find(sub,type);
                if (result!=null) return result;
            }
        }
        return null;
    }
    private static void layout(Container c) {
        c.doLayout();
        for (var child : c.getComponents()) if (child instanceof Container sub) layout(sub);
    }
    private static void paint(Path root, Path sample) throws Exception {
        var panel = new AtomicReference<ModPanel>();
        var ready = new java.util.concurrent.CountDownLatch(1);
        SwingUtilities.invokeAndWait(()->{
            HorizonTheme.start();
            check(HorizonTheme.isBlue() && UIManager.getColor("Panel.background").equals(HorizonTheme.PANEL),"default palette");
            HorizonTheme.apply(false,true);
            HorizonTheme.start();
            check(!HorizonTheme.isBlue(),"restore original");
            HorizonTheme.apply(true,true);
            HorizonTheme.start();
            check(HorizonTheme.isBlue(),"restore blue");
            var p = new ModPanel(); panel.set(p);
            JTable table=find(p,JTable.class);
            table.getModel().addTableModelListener(e->{ if (table.getRowCount()==1) ready.countDown(); });
            p.importFiles(List.of(sample));
        });
        check(ready.await(10,java.util.concurrent.TimeUnit.SECONDS),"asynchronous load");
        SwingUtilities.invokeAndWait(()->{
            ModPanel p=panel.get();
            JTable table=find(p,JTable.class);
            check(table.getValueAt(0,3).equals(2) && table.getValueAt(0,4).equals(2),"inventory displayed");
            table.setValueAt(false,0,0);
            check(table.getValueAt(0,7).equals("Disabled"),"toggle active");
            table.setValueAt(true,0,0);
            p.setSize(940,580);
            layout(p);
            var image = new BufferedImage(940,580,BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics(); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON); p.printAll(g); g.dispose();
            check((image.getRGB(3,3)&0xffffff)==0x131F33,"rendered palette");
            try { ImageIO.write(image,"png",root.resolve("panel.png").toFile()); }
            catch (IOException ex) { throw new UncheckedIOException(ex); }
        });
    }
}
