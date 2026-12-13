"""Build both macOS mods using a local Minecraft installation."""
from pathlib import Path
from zipfile import ZipFile
from tempfile import TemporaryDirectory
from io import BytesIO
import hashlib, json, os, subprocess, sys

repo = Path(__file__).resolve().parent
mc = Path(os.environ.get("MC_DIR", Path.home() / "Library/Application Support/minecraft")).resolve()
java = Path(os.environ.get("JAVA_HOME", mc / "runtime/java-runtime-epsilon/mac-os-arm64/java-runtime-epsilon/jre.bundle/Contents/Home")).resolve() / "bin"
src = Path(sys.argv[1]).expanduser() if len(sys.argv)>1 else mc / "W2K-3.0.jar"
original = src.read_bytes()
if hashlib.sha256(original).hexdigest() != "67c5816989348fbd74fb351073b10d8d4492dec8658f35f214386f6f343dc554":
    sys.exit("Unrecognised W2K build. See README for the supported original.")
lib = mc / "libraries"
asm = lib / "org/ow2/asm/asm/9.10.1/asm-9.10.1.jar"
game = "fabric-loader-0.20.1-26.2"
api = mc / "mods/fabric-api-0.161.2+26.2.jar"
paths = [mc/"versions"/game/(game+".jar"), lib/"net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar"]
for name in ["com/mojang/brigadier/1.3.10", "com/google/guava/guava/33.6.0-jre", "com/google/code/gson/gson/2.14.0", "org/apache/logging/log4j/log4j-api/2.26.0"]:
    paths.extend(sorted((lib/name).glob("*.jar")))
for path in [java/"javac", java/"jar", java/"java", asm, api, *paths]:
    if not path.is_file():
        sys.exit("Missing file: "+str(path))

def rewrite(data, changes):
    buf = BytesIO()
    with ZipFile(BytesIO(data)) as old, ZipFile(buf,"w") as new:
        for item in old.infolist():
            new.writestr(item,changes[item.filename] if item.filename in changes else old.read(item))
    with ZipFile(buf) as z:
        if z.testzip() or any(z.read(k)!=v for k,v in changes.items()):
            raise ValueError("Archive verification failed")
    return buf.getvalue()

with TemporaryDirectory() as temp:
    work = Path(temp)
    def run(tool,*args):
        subprocess.run([java/tool,*args],cwd=work,check=True)
    inner = "META-INF/jars/Blackbox.jar"
    bootstrap = "me/videogamesm12/w2k/blackbox/Bootstrapper.class"
    with ZipFile(BytesIO(original)) as z, ZipFile(api) as fabric:
        blackbox = z.read(inner)
        meta = json.loads(z.read("fabric.mod.json"))
        for archive,prefix in [(z,"META-INF/jars/"),(fabric,"META-INF/jars/fabric-lifecycle-events-v1-"),(fabric,"META-INF/jars/fabric-api-base-")]:
            for name in archive.namelist():
                if name.startswith(prefix) and name.endswith(".jar"):
                    dep = work/Path(name).name
                    dep.write_bytes(archive.read(name))
                    paths.append(dep)
    with ZipFile(BytesIO(blackbox)) as z:
        (work/"original.class").write_bytes(z.read(bootstrap))
    run("javac","-cp",asm,"-d",work,repo/"patch/Fix.java")
    run("java","-cp",os.pathsep.join([str(work),str(asm)]),"Fix")
    patched = rewrite(blackbox,{bootstrap:(work/"fixed.class").read_bytes()})
    meta["jars"] = [e for e in meta["jars"] if e["file"]!="META-INF/jars/Integrator.jar"]
    mod = rewrite(original,{inner:patched,"fabric.mod.json":json.dumps(meta,indent=2).encode()})
    classes = work/"classes"
    classes.mkdir()
    run("javac","-proc:none","-cp",os.pathsep.join(map(str,paths)),"-d",classes,*sorted((repo/"src").glob("*.java")))
    for name in ["fabric.mod.json","LICENSE","NOTICE.md"]:
        (classes/name).write_bytes((repo/name).read_bytes())
    run("jar","cf","companion.jar","-C",classes,".")
    out = repo/"dist"
    out.mkdir(exist_ok=True)
    (out/"Blackbox-Mac-1.3.jar").write_bytes((work/"companion.jar").read_bytes())
    (out/"W2K-3.0-macfix2.jar").write_bytes(mod)
    print("Built both mods in",out)
