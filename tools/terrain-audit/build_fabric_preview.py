"""Build a LOCAL, unsigned Fabric 26.3 preview over the specific previously verified release.
Not a source-only build; not suitable for republishing third-party assets without review.
"""
import argparse, copy, hashlib, json, os, re, shutil, subprocess, tempfile, zipfile
from pathlib import Path, PurePosixPath

BASE_DIGEST = "6f5ae817f28901d155341d841685f386e4a2399478499587798306007ae318f9"
BASE_COMMIT = "df896f44c833eee70d4b91fed020bf20256b10c8"
ROOT = Path(__file__).resolve().parents[2]
SHARED = "shared-terrain/src/main/java/"
FABRIC = "mc26_3/fabric/src/main/java/"
RES = "mc26_3/fabric/src/main/resources/"

def git(*a):
    return subprocess.check_output(["git","-C",str(ROOT),*a])
def require(ok, message):
    if not ok:
        raise SystemExit(message)
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-jar",type=Path,required=True,help="original Terra Alpina 0.15.21 Scottish Highlands MC26.3 Fabric JAR")
    parser.add_argument("--javac-args",type=Path,required=True,help="original port's javac_args.txt (only its classpath is used)")
    parser.add_argument("--output",type=Path,required=True,help="new local file, never overwrite")
    parser.add_argument("--preview-label",help="Optional SemVer build metadata shown by Fabric, e.g. natural.alpha.2; changes only version, not mod id.")
    a=parser.parse_args()
    base=a.base_jar.resolve();out=a.output.resolve()
    require(not out.exists() and out!=base and out.parent.is_dir(),"Choose a new JAR path under an existing directory.")
    require(hashlib.sha256(base.read_bytes()).hexdigest()==BASE_DIGEST,"Wrong baseline JAR; no output written.")
    require(not git("status","--porcelain","--untracked-files=normal","--","shared-terrain/src","mc26_3/fabric/src").strip(),
            "Commit or separate working changes in the source folders before building.")
    paths=[s.decode("utf-8") for s in git("diff","--name-only","--no-renames","-z",BASE_COMMIT,"HEAD","--",SHARED,FABRIC,RES).split(b"\0") if s]
    sources={};resources={}
    for rel in paths:
        f=ROOT/rel
        require(f.is_file() and not f.is_symlink(),"Renames/deletions or links require a fresh base: "+rel)
        if rel.startswith(RES):
            dest=rel[len(RES):]
            require(not (dest.startswith("META-INF/") or dest.endswith((".class",".jar"))),"Unsupported resource override: "+rel)
            resources[dest]=f
        elif rel.endswith(".java"):
            name=rel[len(SHARED) if rel.startswith(SHARED) else len(FABRIC):]
            if rel.startswith(SHARED) and (ROOT/FABRIC/name).is_file() and FABRIC+name not in paths:
                continue  # An explicit port override takes precedence.
            sources[name[:-5]]=ROOT/FABRIC/name if (ROOT/FABRIC/name).is_file() else f
        else:
            raise SystemExit("Unrecognised input: "+rel)
    require(sources or resources,"No runtime changes against the base commit.")
    args=a.javac_args.read_text("utf-8-sig").splitlines()
    require("-cp" in args, "Expected one quoted classpath line after -cp.")
    recipe_cp=args[args.index("-cp")+1].strip().strip('"')
    sep=";" if ";" in recipe_cp else os.pathsep
    dep=[Path(p) for p in recipe_cp.split(sep) if p]
    deps=[p for p in dep if p.name!="terra-alpina-0.15.21-optimized.jar.bak" and p.resolve()!=base]
    require(all(p.is_file() for p in deps),"The supplied recipe references missing local dependencies.")
    jhome=os.environ.get("JAVA_HOME")
    jc=str(Path(jhome,"bin","javac.exe" if os.name=="nt" else "javac")) if jhome else shutil.which("javac")
    require(jc,"Set JAVA_HOME to JDK 25.")
    with tempfile.TemporaryDirectory(prefix="terra-alpina-preview-") as td, zipfile.ZipFile(base) as original:
        t=Path(td);classes=t/"classes";classes.mkdir();empty=t/"no-additional-sources";empty.mkdir()
        entries=original.namelist();require(len(set(entries))==len(entries), "Duplicate ZIP entries in baseline.")
        require(not any(re.match(r"(?i)^META-INF/.*\.(SF|RSA|DSA|EC)$",n) for n in entries), "Signed JAR: unsupported.")
        meta=json.loads(original.read("fabric.mod.json"))
        require(meta.get("id")=="terra_alpina" and meta.get("depends",{}).get("minecraft")=="26.3","Unexpected baseline metadata.")
        if a.preview_label:
            require(re.fullmatch(r"[a-z0-9-]+(?:[.][a-z0-9-]+)*",a.preview_label),"Invalid preview build label.")
            require("fabric.mod.json" not in resources and "+" not in meta["version"],"Refusing to overwrite an existing version label or manifest edit.")
            mark={**meta,"version":meta["version"]+"+"+a.preview_label}
            descriptor=t/"fabric.mod.json"
            descriptor.write_text(json.dumps(mark,ensure_ascii=False,indent=2)+chr(10),encoding="utf-8")
            resources["fabric.mod.json"]=descriptor
        # Recovered shared sources use a Java-17 compatibility shim absent from
        # the historical Java-25 JAR. Include this specific project-owned class
        # only when changed source actually references it; keep javac sourcepath closed.
        shim="dev/terraalpina/terrain/MathCompat"
        if shim+".class" not in entries and any("MathCompat." in p.read_text("utf-8-sig") for p in sources.values()):
            src=ROOT/SHARED/(shim+".java")
            require(src.is_file() and not src.is_symlink(),"Missing MathCompat source dependency.")
            sources[shim]=src
        if sources:
            raw=["--release","25","-proc:none","-encoding","UTF-8","-cp",os.pathsep.join(p.as_posix() for p in [base,*deps]),"-sourcepath",empty.as_posix(),"-d",classes.as_posix(),*[p.as_posix() for p in sources.values()]]
            argfile=t/"compile.args";argfile.write_text("\n".join('"'+s.replace('"','\\"')+'"' for s in raw),encoding="utf-8")
            subprocess.run([jc,"@"+str(argfile)],check=True)
        changed={p.relative_to(classes).as_posix():p for p in classes.rglob("*.class")}
        owned=lambda n:n.endswith(".class") and n.removesuffix(".class").split("$",1)[0] in sources
        require(all(owned(n) for n in changed),"Unexpected compiler output; review manually.")
        require(all(k+".class" in changed for k in sources),"Missing top-level class.")
        overrides={**resources,**changed}
        tempout=t/"preview.jar"
        with zipfile.ZipFile(tempout,"w",compression=zipfile.ZIP_DEFLATED) as z:
            for info in original.infolist():
                if not owned(info.filename) and info.filename not in overrides:
                    z.writestr(copy.copy(info),original.read(info))
            for n,p in sorted(overrides.items()):z.write(p,n)
        with zipfile.ZipFile(tempout) as new:
            require(new.testzip() is None,"CRC validation failed.")
            expected={n for n in entries if not owned(n)} | set(overrides)
            require(set(new.namelist())==expected,"Unexpected output inventory.")
            require(all(new.read(n)==original.read(n) for n in expected-set(overrides)),"Unrelated entry changed.")
            require(all(new.read(n)==p.read_bytes() for n,p in overrides.items()),"Override mismatch.")
            for n in resources:
                if n.endswith((".json",".mcmeta")):json.loads(new.read(n).decode("utf-8-sig"))
            info=json.loads(new.read("fabric.mod.json"))
            if a.preview_label:require(info=={**meta,"version":meta["version"]+"+"+a.preview_label},"Unexpected change to Fabric descriptor.")
            for entry in info.get("entrypoints",{}).values():
                for spec in entry:
                    v=spec if isinstance(spec,str) else spec["value"]
                    require(v.split("::")[0].replace(".","/")+".class" in expected,"Entrypoint missing: "+v)
        with tempout.open("rb") as src,out.open("xb") as dst:shutil.copyfileobj(src,dst)
    print("Preview:",out)
    print("SHA256:",hashlib.sha256(out.read_bytes()).hexdigest())
    print("Source classes replaced:",len(sources),"; compiled entries:",len(changed),"; resource overrides:",len(resources))

if __name__=="__main__":
    main()
