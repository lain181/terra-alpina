"""Capture the real Fabric column-query API. Use a local JDK 25 and the same installed
MC 26.3 runtime for both snapshots. No network, downloads, game launch, or user worlds."""
import argparse, os, subprocess, tempfile
from pathlib import Path

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--jar",required=True,type=Path);p.add_argument("--runtime-classpath",required=True,type=Path,help="UTF-8 file containing one complete local game runtime classpath")
    p.add_argument("--sites",required=True,type=Path,help="one site per line: label seed x0 z0 width step")
    p.add_argument("--out",required=True,type=Path);p.add_argument("--generation",type=int,default=17);p.add_argument("--reverse",action="store_true")
    a=p.parse_args();h=os.environ.get("JAVA_HOME")
    if not h:p.error("JAVA_HOME must point to JDK 25")
    h=Path(h);jar=a.jar.resolve();sites=a.sites.resolve();out=a.out.resolve()
    if out.exists() and any(out.iterdir()):p.error("output must be new or empty")
    if not jar.is_file() or not sites.is_file():p.error("missing JAR or sites")
    cp=str(jar)+os.pathsep+a.runtime_classpath.read_text(encoding="utf-8-sig").strip()
    src=Path(__file__).with_name("MicroColumnCapture.java").resolve()
    exe=".exe" if os.name=="nt" else ""
    with tempfile.TemporaryDirectory(prefix="alpina-column-test-") as tmp:
        subprocess.run([h/"bin"/("javac"+exe),"--release","25","-proc:none","-encoding","UTF-8","-cp",cp,"-d",tmp,src],cwd=tmp,check=True)
        args=[h/"bin"/("java"+exe),"-Xmx950m","-XX:ActiveProcessorCount=2","-Djava.awt.headless=true","-cp",tmp+os.pathsep+cp,"dev.terraalpina.minecraft.MicroColumnCapture",out,sites,str(a.generation)]
        subprocess.run(args+(["reverse"] if a.reverse else []),cwd=tmp,check=True)
if __name__=="__main__":main()
