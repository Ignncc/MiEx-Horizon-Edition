package nl.bramstout.mcworldexporter.horizon;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** Offline checks run before MiEx initializes networking, Swing or any world. */
public final class HorizonCli {
    private HorizonCli() {}
    public static final String VERSION = "MiEx – Horizon Edition 0.1.1-beta";
    public static int run(String[] args) {
        if (args.length==0) return -1;
        if (args[0].equals("--horizon-version")) { System.out.println(VERSION); return 0; }
        boolean world = args[0].equals("--horizon-check");
        if (!world && !args[0].equals("--hmod-scan")) return -1;
        if (args.length<2) {
            System.err.println("--hmod-scan file.hmod ... | --horizon-check WORLD [file.hmod ...]");
            return 2;
        }
        var mods = new ArrayList<Hmod>();
        int exit = 0;
        for (int i=world?2:1; i<args.length; i++) {
            try {
                var mod = HmodScanner.scan(Path.of(args[i]));
                mods.add(mod);
                System.out.println(mod.summary());
                for (var kind : Hmod.Kind.values()) for (var id : mod.ids(kind))
                    System.out.println("  " + kind.label + "  " + id);
                mod.warnings().forEach(w -> System.err.println("Warning: " + w));
            } catch (IOException | RuntimeException e) {
                System.err.println(args[i] + ": " + e.getMessage());
                exit = 2;
            }
        }
        var conflicts = Hmod.conflicts(mods);
        conflicts.forEach(System.err::println);
        if (world) {
            try { System.out.println(HorizonWorld.check(Path.of(args[1]), mods)); }
            catch (IOException | RuntimeException e) { System.err.println(e); return 2; }
        }
        return exit!=0 ? exit : conflicts.isEmpty() ? 0 : 1;
    }
}
