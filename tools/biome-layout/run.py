import argparse, os, subprocess, tempfile
from pathlib import Path
p=argparse.ArgumentParser(description="Survey actual 26.3 mod biome keys, same terrain, both palettes")
p.add_argument("--jar",type=Path,required=True)
p.add_argument("--runtime-classpath",type=Path,required=True,help="Text file containing your exact local MC 26.3 + Fabric runtime classpath, OS-delimited on one line.")
p.add_argument("--output",type=Path,required=True)
p.add_argument("--jdk",type=Path,required=True)
p.add_argument("--preset",type=Path,default=Path(__file__).resolve().parents[2]/"mc26_3/fabric/src/main/resources/data/terra_alpina/worldgen/world_preset/alpine.json")
p.add_argument("--coast-regression",action="store_true",help="Run the independent fixed-coordinate habitat regression instead of the full atlas.")
a=p.parse_args()
with tempfile.TemporaryDirectory() as t:
    d=Path(t)
    cp=os.pathsep.join([d.as_posix(),a.jar.resolve().as_posix(),a.runtime_classpath.read_text("utf-8-sig").strip().replace(chr(92),"/")])
    def call(tool,args):
        f=d/(tool+".args")
        f.write_text(chr(10).join(chr(34)+str(s).replace(chr(92),"/")+chr(34) for s in args),encoding="utf-8")
        exe=a.jdk.resolve()/"bin"/(tool+(".exe" if os.name=="nt" else ""))
        subprocess.run([exe,"@"+str(f)],check=True,cwd=d)
    src=Path(__file__).with_name("BiomeLayoutSurvey.java").resolve()
    sources=[src.as_posix()]
    if a.coast_regression:sources.append(src.with_name("CoastRegression.java").as_posix())
    call("javac",["--release","25","-proc:none","-cp",cp,"-d",d.as_posix(),*sources])
    main="CoastRegression" if a.coast_regression else "BiomeLayoutSurvey"
    call("java",["-Xmx1500m","-Djava.awt.headless=true","-cp",cp,"dev.terraalpina.minecraft."+main,a.preset.resolve().as_posix(),a.output.resolve().as_posix()])
