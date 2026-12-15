package nl.bramstout.mcworldexporter.horizon;

import java.awt.Component;
import java.awt.Container;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.regex.Pattern;
import javax.swing.*;
import nl.bramstout.mcworldexporter.*;
import nl.bramstout.mcworldexporter.export.Exporter;
import nl.bramstout.mcworldexporter.model.*;
import nl.bramstout.mcworldexporter.parallel.BackgroundThread;
import nl.bramstout.mcworldexporter.resourcepack.ResourcePacks;
import nl.bramstout.mcworldexporter.world.BlockRegistry;

/** Run with a virtual display in the isolated directory created by anvil_demo.py. */
public final class ExportTest {
    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }

    private static JButton findApply(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton b && "Apply to MiEx".equals(b.getText())) return b;
            if (child instanceof Container c) {
                var match = findApply(c);
                if (match!=null) return match;
            }
        }
        return null;
    }

    private static void applyViaDialog(MCWorldExporter app, Path file) throws Exception {
        JDialog[] dialog = new JDialog[1];
        SwingUtilities.invokeAndWait(() -> {
            dialog[0] = ModPanel.dialog(app.getUI());
            ((ModPanel)dialog[0].getContentPane()).importFiles(List.of(file));
        });
        boolean[] clicked = {false};
        for (int i=0; i<200 && !clicked[0]; i++) {
            Thread.sleep(50);
            SwingUtilities.invokeAndWait(() -> {
                var button = findApply(dialog[0]);
                if (button!=null && button.isEnabled()) {
                    button.doClick();
                    clicked[0] = true;
                }
            });
        }
        require(clicked[0],"Import failed to enable Apply to MiEx");
        BackgroundThread.waitUntilDoneWithBackgroundTasks();
        SwingUtilities.invokeAndWait(() -> dialog[0].dispose());
    }

    private static void verifyExport() throws IOException {
        require(Files.size(Path.of("demo.usd"))>0, "Empty USD");
        String texture = "assets/midnight_demo/textures/block/tile.png";
        String materials = Files.readString(Path.of("demo_materials.usd"));
        require(materials.contains("UsdPreviewSurface"), "Missing universal USD surface");
        require(materials.contains(texture),"USD material does not reference " + texture);
        var counts = Pattern.compile("faceVertexCounts\\s*=\\s*\\[([^]]*)\\]");
        int faces = 0;
        boolean uv = false;
        try (var files = Files.walk(Path.of("demo_chunks"))) {
            for (var file : files.filter(f->f.toString().endsWith(".usd")).toList()) {
                String chunk = Files.readString(file);
                var match = counts.matcher(chunk);
                int n = 0;
                while (match.find()) n += (int)Pattern.compile("\\b4\\b").matcher(match.group(1)).results().count();
                System.out.println(file + " quads=" + n);
                if (n>0 && chunk.contains("primvars:st") && chunk.contains("points = [(")) uv=true;
                faces += n;
            }
        }
        require(faces>=12 && uv,"Expected two cubes and UVs in chunk USD, quads="+faces+", UV="+uv);
        require(BlockStateRegistry.missingBlockStates.isEmpty(), "Missing states " + BlockStateRegistry.missingBlockStates);
        require(ModelRegistry.missingModels.isEmpty(), "Missing models " + ModelRegistry.missingModels);
    }

    private static void run(Path file) throws Exception {
        MCWorldExporter.cliMode = true;
        MCWorldExporter.offlineMode = true;
        MCWorldExporter.skipWorldResourcePackCheck = true;
        HorizonTheme.start();
        var app = new MCWorldExporter();
        BackgroundThread.waitUntilDoneWithBackgroundTasks();
        ResourcePacks.setActiveResourcePackUUIDs(List.of("ordinary_pack","base_resource_pack"));
        var original = List.copyOf(ResourcePacks.getActiveResourcePacks());
        require(original.size()==2,"Offline fixture packs");
        require(ResourcePacks.getBlockStateHandler("midnight_demo:lamp")==null,"Expected unmodified baseline");
        applyViaDialog(app,file);
        require(ResourcePacks.getActiveResourcePacks().containsAll(original),"Lost vanilla pack");
        require(ResourcePacks.getActiveResourcePacks().size()==3,"Horizon pack not activated");
        app.setWorld(new File("world").getAbsoluteFile(),"Demo",null);
        BackgroundThread.waitUntilDoneWithBackgroundTasks();
        require(app.getWorld()!=null,"Anvil world did not open");
        for (String key : List.of("lamp","tile")) {
            String id = "midnight_demo:" + key;
            int block = app.getWorld().getBlockId(key.equals("lamp") ? 4 : 8,4,4,0);
            require(id.equals(BlockRegistry.getBlock(block).getName()), "Wrong palette ID for " + key);
            require(ResourcePacks.getBlockStateHandler(id)!=null,"Missing " + id);
            var model = ModelRegistry.getModel(ModelRegistry.getIdForName("midnight_demo:block/"+key,false));
            require(model.getFaces().size()==6,"Incomplete geometry for " + id);
            for (var face : model.getFaces())
                require("midnight_demo:block/tile".equals(model.getTexture(face.getTexture())),"Wrong texture for " + id);
            System.out.println("Resolved " + id + " with six textured faces");
        }
        app.getActiveExportBounds().set(0,0,0,15,15,15);
        Config.removeCaves = false;
        Exporter.export(new File("demo.usd").getAbsoluteFile());
        verifyExport();
        var texture = ResourcePacks.getTexture("midnight_demo:block/tile");
        HorizonPack.apply(List.of());
        require(ResourcePacks.getActiveResourcePacks().equals(original),"Pack order changed");
        require(ResourcePacks.getBlockStateHandler("midnight_demo:lamp")==null,"Pack still enabled");
        require(texture.isFile(),"Old USD lost its texture");
        System.out.println("PASS Anvil -> lamp + tile -> USD geometry, UV and texture; pack deactivation");
    }

    public static void main(String[] args) {
        try { run(Path.of(args[0])); }
        catch (Throwable ex) { ex.printStackTrace(); System.exit(1); }
        System.exit(0);
    }
}
