import java.io.*;
import java.util.*;
import java.util.zip.InflaterInputStream;
import nl.bramstout.mcworldexporter.nbt.*;

/** Optional external smoke test for a vanilla Java 1.21.1 region with zlib-compressed chunks. */
public final class AnvilFixtureTest {
    public static void main(String[] args) throws Exception {
        int chunks = 0, sections = 0;
        var names = new TreeSet<String>();
        try (var region = new RandomAccessFile(args[0],"r")) {
            for (int slot=0;slot<1024;slot++) {
                region.seek(slot*4L);
                int offset=region.readInt() >>> 8;
                if (offset==0) continue;
                region.seek(offset*4096L);
                int length=region.readInt();
                if (length<2 || length>1024*1024 || region.readUnsignedByte()!=2)
                    throw new IOException("Unexpected fixture format");
                byte[] chunk=new byte[length-1];
                region.readFully(chunk);
                try (var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(chunk)))) {
                    var root=(NbtTagCompound)NbtTag.readFromStream(in);
                    try {
                        chunks++;
                        var list=(NbtTagList)root.get("sections");
                        for (NbtTag section:list.getData()) {
                            var states=(NbtTagCompound)((NbtTagCompound)section).get("block_states");
                            if (states==null) continue;
                            sections++;
                            var palette=(NbtTagList)states.get("palette");
                            for (var x:palette.getData())
                                names.add(((NbtTagString)((NbtTagCompound)x).get("Name","id","")).getData());
                        }
                    } finally { root.free(); }
                }
            }
        }
        if (chunks==0 || sections==0 || !names.contains("minecraft:air")) throw new AssertionError("Bad palette");
        System.out.printf("Anvil fixture: %d chunks, %d sections with block states, %d unique names%n",
            chunks,sections,names.size());
    }
}
