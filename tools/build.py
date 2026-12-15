"""Build the standalone MiEx application from source. No downloads or input JAR required."""
from pathlib import Path
import hashlib
import os
import shutil
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
os.chdir(ROOT)
OUT = Path("build/horizon")
DIST = Path("dist")
NAME = "MiEx-Horizon-Beta-0.1.1.jar"
MAIN = "nl.bramstout.mcworldexporter.MCWorldExporter"
LIBS = [Path("libs", name + ".jar") for name in
        ("gson-2.10.1", "leveldb-1.0.1-uber", "aircompressor", "bson")]
JAVAC = ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-encoding", "UTF-8",
         "-proc:none", "-source", "21", "-target", "21"]


def run(*args):
    subprocess.run(list(map(str, args)), check=True)


def compile_sources(source, target, classpath):
    target.mkdir(parents=True)
    files = sorted(source.rglob("*.java"))
    listing = target.with_suffix(".args")
    listing.write_text("".join('"' + p.as_posix() + '"\n' for p in files), encoding="utf-8")
    run(*JAVAC, "-d", target, "-cp", os.pathsep.join(map(str, classpath)), "@" + str(listing))
    print(f"Compiled {len(files)} Java sources in {source}", flush=True)


def package(dest):
    # Stable timestamps, ordering and attributes allow repeat builds with the same toolchain.
    with zipfile.ZipFile(dest, "w") as out:
        def put(name, data):
            if name in out.NameToInfo:
                raise ValueError(f"Duplicate archive entry: {name}")
            entry = zipfile.ZipInfo(name, (2000, 1, 1, 0, 0, 0))
            entry.create_system = 3
            entry.external_attr = 0o100644 << 16
            out.writestr(entry, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=6)
        put("META-INF/MANIFEST.MF", (
            f"Manifest-Version: 1.0\r\nMain-Class: {MAIN}\r\n"
            "Implementation-Title: MiEx - Horizon Edition\r\nImplementation-Version: 0.1.1-beta\r\n\r\n"
        ).encode())
        put("META-INF/MiEx-LICENSE.txt", Path("LICENSE").read_bytes())
        for root in (OUT / "classes", Path("src")):
            for p in sorted(root.rglob("*")):
                if p.is_file() and p.suffix != ".java":
                    put(p.relative_to(root).as_posix(), p.read_bytes())
        for lib in LIBS:
            with zipfile.ZipFile(lib) as jar:
                for info in jar.infolist():
                    path = info.filename
                    if info.is_dir() or path.endswith("module-info.class") or path == "META-INF/MANIFEST.MF":
                        continue
                    if path.startswith("META-INF/") and path.endswith((".SF", ".RSA", ".DSA")):
                        continue
                    if path in out.NameToInfo and path.startswith("META-INF/"):
                        path = "META-INF/" + lib.stem + "/" + path[9:]
                    put(path, jar.read(info))
    with zipfile.ZipFile(dest) as jar:
        if jar.testzip():
            raise RuntimeError("JAR validation failed")
        for path in ["about.txt", "noise.dat", "default_data/base_resource_pack/miex_lighting.json",
                     MAIN.replace(".", "/") + ".class", "com/google/gson/Gson.class"]:
            jar.getinfo(path)


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    DIST.mkdir(exist_ok=True)
    for f in (DIST / NAME, DIST / (NAME + ".sha256")):
        f.unlink(missing_ok=True)
    compile_sources(Path("src"), OUT / "classes", LIBS)
    jar = OUT / NAME
    package(jar)
    run(sys.executable, "tools/demo.py", OUT / "midnight_demo.hmod")
    compile_sources(Path("tests"), OUT / "tests", [jar])
    run("java", "-Xmx192m", "-Djava.awt.headless=true", "-Djava.util.prefs.userRoot=" + str(OUT.absolute() / "prefs"),
        "-cp", os.pathsep.join(map(str, [jar, OUT / "tests"])), "HorizonTest", OUT)
    run("java", "-Xmx192m", "-Djava.awt.headless=true", "-cp", os.pathsep.join(map(str, [jar, OUT / "tests"])),
        "nl.bramstout.mcworldexporter.horizon.PackTest", OUT)
    run("java", "-Djava.awt.headless=true", "-jar", jar, "--horizon-version")
    run("java", "-Djava.awt.headless=true", "-jar", jar, "--hmod-scan", OUT / "midnight_demo.hmod")
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    shutil.copyfile(jar, DIST / NAME)
    (DIST / (NAME + ".sha256")).write_text(f"{digest}  {NAME}\n", encoding="ascii")
    print(digest, DIST / NAME)


if __name__ == "__main__":
    main()
