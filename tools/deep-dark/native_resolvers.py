"""Create a TEST-ONLY mini mod, boot a flat native server, use six registered Alpina presets
and validate the real direct + cached biome resolvers. No upstream code/mappings are distributed."""
import argparse, os, shutil, subprocess, zipfile, json
from pathlib import Path
p=argparse.ArgumentParser(description=__doc__);p.add_argument('jar',type=Path);p.add_argument('deps',type=Path);p.add_argument('run',type=Path);p.add_argument('--port',type=int,default=25632);p.add_argument('--features-only',action='store_true',help='fast path: resolve six real feature lists, omit terrain sampling');a=p.parse_args()
dep,base,run=a.deps.resolve(),a.jar.resolve(),a.run.resolve();run.mkdir(parents=True,exist_ok=False)
mods=run/'mods';mods.mkdir();c=run/'classes';c.mkdir();jd=dep/'jdk25/bin'
features=list(sorted((dep/'fabric-api-unpacked/META-INF/jars').glob('fabric-lifecycle-events*.jar')))+list(sorted((dep/'fabric-api-unpacked/META-INF/jars').glob('fabric-api-base*.jar')))
cp=os.pathsep.join([str(base),str(dep/'fabric-loader.jar'),*map(str,features),(dep/'alpha8-classpath.txt').read_text().strip()])
subprocess.run([str(jd/'javac'),'--release','25','-encoding','UTF-8','-proc:none','-cp',cp,'-sourcepath',str(run/'empty'),'-d',str(c),str(Path(__file__).with_name('NativeResolverProbe.java'))],check=True)
with zipfile.ZipFile(mods/'dev-only-probe.jar','w') as z:
 for f in c.rglob('*.class'):z.write(f,f.relative_to(c).as_posix())
 z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='alpina_resolver_test',version='1.0',environment='server',entrypoints={'main':['dev.terraalpina.minecraft.NativeResolverProbe']},depends={'terra_alpina':'*','fabric-lifecycle-events-v1':'*'})))
shutil.copyfile(base,mods/base.name);shutil.copyfile(dep/'fabric-api.jar',mods/'fabric-api.jar')
(run/'eula.txt').write_text('eula=true\n');(run/'server.properties').write_text(f'server-port={a.port}\nserver-ip=127.0.0.1\nonline-mode=false\nlevel-type=minecraft:flat\nlevel-seed=12345\ngenerate-structures=false\nmax-tick-time=-1\nview-distance=3\nsimulation-distance=3\n')
cp=os.pathsep.join([str(dep/'fabric-loader.jar'),str(dep/'fabric-libs/*'),str(dep/'server.jar')])
with (run/'console.log').open('w') as log:
 subprocess.run([str(jd/'java'),'-Xmx1200m','-XX:ActiveProcessorCount=2','-Dalpina.test.featuresOnly='+str(a.features_only).lower(),'-cp',cp,'net.fabricmc.loader.impl.launch.knot.KnotServer','nogui'],cwd=run,stdout=log,stderr=subprocess.STDOUT,timeout=450,check=True)
lines=[l for l in (run/'console.log').read_text().splitlines() if any(v in l for v in ('REGISTRY_PROBE','RESOLVER_PROBE','FEATURE_PROBE','DEEP_DARK_NATIVE_RESOLVERS_'))]
print('\n'.join(lines));assert any('DEEP_DARK_NATIVE_RESOLVERS_PASS' in l for l in lines),run/'console.log'
