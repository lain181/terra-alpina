"""Compile and test the edited 26.3 classes against the user's local release classpath.
Usage: python tools/test-cave-modes.py LEGACY_PROJECT_ROOT PATH_TO_JDK_BIN
The legacy project's immutable output JAR and Gradle/Prism dependency cache are inputs.
A temporary directory holds all class and response files. No downloads or game modifications.
"""
from pathlib import Path
import tempfile, subprocess, sys, json, os, re, zipfile
base=Path(sys.argv[1]).resolve(); jdk=Path(sys.argv[2]).resolve(); root=Path(__file__).resolve().parents[1]
m=Path('mc26_3/fabric'); orig=base/m; current=root/m/'src/main'; j=current/'java/dev/terraalpina/minecraft'; r=current/'resources'
jar=base/'outputs/terra-alpina-0.15.21-scottish-highlands-mc26.3-fabric.jar'
with zipfile.ZipFile(jar) as z: assert z.testzip() is None
old=(orig/'build/javac_args.txt').read_text(encoding='utf-8-sig').splitlines()
cp=old[old.index('-cp')+1].strip('"').split(os.pathsep)
cp=[str(jar)]+[v for v in cp if Path(v).is_file() and not v.lower().endswith('.jar.bak')]
assert len(cp)>30
ref=json.loads((r/'data/terra_alpina/worldgen/world_preset/alpine.json').read_text(encoding='utf8')); dref=ref['dimensions']; key='minecraft:overworld'
assert dref[key]['generator'].get('cave_mode','alpina')=='alpina'
tag=json.loads((r/'data/minecraft/tags/worldgen/world_preset/normal.json').read_text())
assert not tag.get('replace',False)
for mode in ('off','vanilla','reduced'):
    name='alpine_caves_'+mode; q=json.loads((r/('data/terra_alpina/worldgen/world_preset/'+name+'.json')).read_text(encoding='utf8'))
    assert q['dimensions'][key]['generator'].pop('cave_mode')==mode
    if mode=='off':
        underground=q['dimensions'][key]['generator']['biome_source']['regions']['underground']
        assert 'deep_dark' not in underground
        underground['deep_dark']='minecraft:deep_dark'
    assert q==ref
    assert 'terra_alpina:'+name in tag['values']
    for lang in ('en_us','ru_ru'):assert 'generator.terra_alpina.'+name in json.loads((r/('assets/terra_alpina/lang/'+lang+'.json')).read_text(encoding='utf8'))
with tempfile.TemporaryDirectory() as work:
    w=Path(work); classes=w/'classes';classes.mkdir();probe=w/'CaveModeProbe.java';probe.write_text("""package dev.terraalpina.minecraft;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
public final class CaveModeProbe {
 public static void main(String[] args) {
  for(CaveMode m: CaveMode.values()) {
   var json=CaveMode.CODEC.encodeStart(JsonOps.INSTANCE,m).getOrThrow();
   if(CaveMode.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow()!=m) throw new AssertionError("codec");
  }
  if(CaveMode.CODEC.parse(JsonOps.INSTANCE,new JsonPrimitive("bad")).error().isEmpty())throw new AssertionError("invalid");
  int kept=0,total=0;
  for(long s: new long[]{0L,77777L,-14321187L,Long.MIN_VALUE})
   for(int x=-32;x<32;x++)for(int z=-32;z<32;z++)for(int id=0;id<3;id++){
    if(CaveMode.OFF.keepOrigin(s,x,z,id)||!CaveMode.VANILLA.keepOrigin(s,x,z,id)||!CaveMode.ALPINA.keepOrigin(s,x,z,id))throw new AssertionError("mode gate");
    boolean take=CaveMode.REDUCED.keepOrigin(s,x,z,id);
    if(take!=CaveMode.REDUCED.keepOrigin(s,x,z,id))throw new AssertionError("unstable");
    if(take) kept++;total++;
   }
  double f=(double)kept/total;
  if(f<0.23||f>0.27)throw new AssertionError(f);
  System.out.printf("PASS: four codec round-trips + invalid ID rejected; REDUCED retained %d of %d source families (%.2f%%).%n",kept,total,100*f);
 }
}""",encoding='utf8')
    args=w/'compile.args'; args.write_text('\n'.join(['--release','25','-encoding','UTF-8','-proc:none','-d','"'+classes.as_posix()+'"','-cp','"'+os.pathsep.join(str(Path(v).as_posix()) for v in cp)+'"',*['"'+v.as_posix()+'"' for v in (j/'AlpinaChunkGenerator.java',j/'CaveMode.java',probe)]]),encoding='utf8')
    subprocess.run([str(jdk/'javac'),'@'+str(args)],check=True)
    args=w/'test.args';args.write_text('-cp\n"'+os.pathsep.join(str(Path(v).as_posix()) for v in [classes,*cp])+'"\ndev.terraalpina.minecraft.CaveModeProbe\n',encoding='utf8')
    subprocess.run([str(jdk/'java'),'@'+str(args)],check=True)
print('PASS: 3 complete presets, localizations and additive world-type tag; compiled real generator + cave mode. In-game world smoke tests are separate.')
