package nl.bramstout.mcworldexporter.horizon;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import nl.bramstout.mcworldexporter.resourcepack.java.ResourcePackJavaEdition;

public final class PackTest {
    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
    private static void reject(Path root, Hmod... mods) throws IOException {
        try { HorizonPack.prepare(root, List.of(mods)); throw new AssertionError("Expected rejection"); }
        catch (IOException ex) { System.out.println("Rejected as expected: " + ex.getMessage()); }
    }
    private static Hmod modified(Path original, String path, String replacement) throws IOException {
        Path file = original.resolveSibling("changed.hmod");
        try (var zip = new ZipFile(original.toFile()); var out = new ZipOutputStream(Files.newOutputStream(file))) {
            for (var entry : Collections.list(zip.entries())) {
                out.putNextEntry(new ZipEntry(entry.getName()));
                if (entry.getName().equals(path)) out.write(replacement.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                else try (var in = zip.getInputStream(entry)) { in.transferTo(out); }
                out.closeEntry();
            }
            out.putNextEntry(new ZipEntry("mod.wasm"));
            out.write(new byte[]{0,97,115,109});
            out.closeEntry();
        }
        return HmodScanner.scan(file);
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory(Path.of(args[0]), "packs");
        for (int i=1; i<args.length; i++) {
            Hmod source = HmodScanner.scan(Path.of(args[i]));
            System.out.println(source.summary() + " -> " + HorizonPack.prepare(root,List.of(source)));
        }
        Path demo = Path.of(args[0], "midnight_demo.hmod");
        Hmod mod = HmodScanner.scan(demo);
        Path pack = HorizonPack.prepare(root,List.of(mod));
        require(pack.equals(HorizonPack.prepare(root,List.of(mod))), "Pack must be reused");
        var javaPack = new ResourcePackJavaEdition(pack.toFile());
        try (var files = Files.walk(pack)) {
            require(files.filter(Files::isRegularFile).count()==7,"Two states, two models, one PNG, a generated template and a marker");
        }
        String template = Files.readString(pack.resolve("materials/minecraft/templates/horizon.json"));
        require(template.contains("\"selection\":[\"midnight_demo:*\"]") && template.contains("UsdPreviewSurface"),
                "The generated material must only target the mod's textures");
        for (String name : List.of("lamp","tile")) {
            require(javaPack.getResource("midnight_demo:"+name,"blockstates","assets",".json").isFile(),name);
            require(javaPack.getModelHandler("midnight_demo:block/"+name)!=null,"Missing model " + name);
        }
        require(javaPack.getTexture("midnight_demo:block/tile").isFile(),"Missing PNG");
        require(HorizonPack.prepare(root,List.of())==null,"Disable selection");
        var copy = modified(demo,"", "");
        require(pack.equals(HorizonPack.prepare(root,List.of(copy))),"Ignore WASM");
        reject(root,mod,copy);
        String model = "assets/midnight_demo/models/block/lamp.json";
        reject(root,modified(demo,model,"{\"parent\":\"midnight_demo:block/lamp\"}"));
        reject(root,modified(demo,model,"{\"parent\":\"midnight_demo:../outside\"}"));
        reject(root,modified(demo,model,"{\"textures\":{\"all\":\"#all\"}}"));
        reject(root,modified(demo,model,"["));
        reject(root,modified(demo,model,"{\"parent\":[\"../outside\"]}"));
        String state = "assets/midnight_demo/blockstates/lamp.json";
        reject(root,modified(demo,state,"{\"variants\":{}}"));
        reject(root,modified(demo,state,"{\"multipart\":[{\"apply\":{\"model\":[\"../outside\"]}}]}"));
        reject(root,modified(demo,model,"{\"textures\":{\"all\":\"midnight_demo:block/con\"}}"));
        Files.writeString(pack.resolve(model),"edited");
        reject(root,mod);
        require(Files.readString(pack.resolve(model)).equals("edited"), "Keep user edits");
        try (var files = Files.list(root)) {
            require(files.noneMatch(p->p.getFileName().toString().startsWith(".horizon-pending-")), "Staging cleanup");
        }
        System.out.println("Static resource pack checks passed");
    }
}
