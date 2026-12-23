"""Compare full MC top materials and regress river connectivity, without launching a client."""
import argparse, os, subprocess, tempfile
from pathlib import Path
p=argparse.ArgumentParser(description=__doc__)
p.add_argument("--jdk",required=True,type=Path);p.add_argument("--jar",required=True,type=Path)
p.add_argument("--runtime-classpath",required=True,type=Path,help="File containing one line: exact 26.3 Minecraft + Fabric runtime classpath")
p.add_argument("--seeds",type=int,nargs="+",default=[77777,2026,12345])
a=p.parse_args();root=Path(__file__).resolve().parents[2]
with tempfile.TemporaryDirectory() as tmp:
    out=Path(tmp);cp=os.pathsep.join([out.as_posix(),a.jar.resolve().as_posix(),a.runtime_classpath.read_text("utf-8-sig").strip().replace(chr(92),"/")])
    def call(tool,argv):
        f=out/(tool+".args")
        f.write_text("\n".join('"'+str(arg).replace(chr(92),"/")+'"' for arg in argv),"utf8")
        exe=a.jdk.resolve()/"bin"/(tool+(".exe" if os.name=="nt" else ""))
        subprocess.run([exe,"@"+str(f)],check=True,cwd=out)
    sources=[root/"mc26_3/fabric/src/main/java/dev/terraalpina/minecraft/RiverBarMaterials.java",Path(__file__).with_name("RiverBarAudit.java").resolve(),Path(__file__).with_name("RiverEdgeAudit.java").resolve(),root/"tools/terrain-audit/FeederAudit.java"]
    call("javac",["--release","25","-proc:none","-encoding","UTF-8","-cp",cp,"-d",out,*sources])
    vm=["-Xmx770m","-XX:ActiveProcessorCount=2","-Djava.awt.headless=true","-cp",cp]
    call("java",[*vm,"dev.terraalpina.minecraft.RiverBarAudit",*a.seeds])
    call("java",[*vm,"dev.terraalpina.minecraft.RiverEdgeAudit",out/"edge.csv"])
    for hold in ("false","true"):
        call("java",["-Dterrain.holdout="+hold,*vm,"dev.terraalpina.terrain.FeederAudit"])
