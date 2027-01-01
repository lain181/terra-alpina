"""Offline audit for the 26.3 Fabric terrain implementation; requires Python 3 and JDK 25."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, help="directory for generated survey maps")
    parser.add_argument("--full", action="store_true", help="also sample marine connectivity, real columns, islands and rivers")
    parser.add_argument("--no-gates", action="store_true", help="report metrics when comparing an older baseline")
    parser.add_argument("--source-root", type=Path, help="different project's source snapshot to test with this harness")
    parser.add_argument("--cold-bench",action="store_true",help="also time a deterministic 9-region fixture and print a height/water fingerprint")
    parser.add_argument("--coast-pilot", action="store_true", help="also check fixed-seed tidal transects and lowland confluences")
    parser.add_argument("--mountain-benches", action="store_true", help="check five physical dry foothill shelves and two region seams")
    args = parser.parse_args()
    here = Path(__file__).resolve().parent
    root = args.source_root.resolve() if args.source_root else here.parents[1]
    home = os.environ.get("JAVA_HOME")
    suffix = ".exe" if os.name == "nt" else ""
    javac = str(Path(home, "bin", "javac" + suffix)) if home else shutil.which("javac")
    java = str(Path(home, "bin", "java" + suffix)) if home else shutil.which("java")
    if not javac or not java:
        parser.error("set JAVA_HOME to JDK 25")
    shared = root / "shared-terrain/src/main/java"
    overlay = root / "mc26_3/fabric/src/main/java"
    files = {f.relative_to(shared): f for f in shared.rglob("*.java")}
    files.update({f.relative_to(overlay): f for f in (overlay / "dev/terraalpina/terrain").glob("*.java")})
    if not files or not (overlay / "dev/terraalpina/terrain/WorldHeightField.java").is_file():
        parser.error("missing Fabric 26.3 source tree")
    with tempfile.TemporaryDirectory(prefix="terra-alpina-audit-") as tmp:
        # FoothillSurfaceAudit exercises real Minecraft blocks and requires the original
        # Fabric/game classpath; keep this runner a JDK-only, offline entry point.
        harness = [f for f in here.glob("*.java") if f.read_text(encoding="utf-8-sig").lstrip().startswith("package dev.terraalpina.terrain;")]
        if not (overlay/"dev/terraalpina/terrain/CoastalTroughs.java").is_file():
            harness=[f for f in harness if f.name not in {"TroughSurvey.java","RidgeStructureAudit.java","LakeSillCheck.java","ShelteredWaterRegression.java"}]
            if args.coast_pilot:parser.error("--coast-pilot requires the alpha3 coastal sources")
        subprocess.run([javac, "-proc:none", "--release", "25", "-encoding", "UTF-8", "-d", tmp,
                        *map(str, files.values()), *map(str, harness)], check=True)
        cmd = [java, "-Xmx1500m", "-XX:ActiveProcessorCount=2", "-Djava.awt.headless=true",
               "-Dterrain.gates=" + str(not args.no_gates).lower(), "-cp", tmp]
        out = [str(args.out.resolve())] if args.out else []
        subprocess.run([*cmd, "dev.terraalpina.terrain.NaturalTerrainAudit", *out], check=True)
        if args.coast_pilot:
            subprocess.run([*cmd,"dev.terraalpina.terrain.RidgeStructureAudit"],check=True)
            subprocess.run([*cmd,"dev.terraalpina.terrain.ShelteredWaterRegression"],check=True)
            subprocess.run([*cmd,"dev.terraalpina.terrain.LakeSillCheck"],check=True)
            sites=Path(tmp)/"candidate-sites.csv"
            with sites.open("w",encoding="utf-8") as f:
                subprocess.run([*cmd,"dev.terraalpina.terrain.TroughSurvey","4"],stdout=f,check=True)
            pilot=[*cmd[:1],"-Dterrain.trough.gates="+str(not args.no_gates).lower(),*cmd[1:]]
            subprocess.run([*pilot,"dev.terraalpina.terrain.TroughWaterCheck",sites],check=True)
            subprocess.run([*cmd,"dev.terraalpina.terrain.FeederAudit"],check=True)
        is_alpha4=(overlay/"dev/terraalpina/terrain/FloodplainGeometry.java").is_file()
        if args.coast_pilot and is_alpha4:
            derived=[*cmd[:1],"-Dterrain.alpha4.gates="+str(not args.no_gates).lower(),*cmd[1:]]
            for audit in ("InletProfileAudit", "FloodplainAudit"):
                subprocess.run([*derived, "dev.terraalpina.terrain."+audit], check=True)
        if args.mountain_benches:
            bench = [*cmd[:1], "-Dterrain.alpha5.gates="+str(not args.no_gates).lower(), *cmd[1:]]
            subprocess.run([*bench, "dev.terraalpina.terrain.MountainBenchAudit"], check=True)
        if args.cold_bench:
            subprocess.run([*cmd, "dev.terraalpina.terrain.ColdRegionBench"], check=True)
        if args.full:
            subprocess.run([*cmd, "dev.terraalpina.terrain.MorphologyAudit", *out], check=True)
            subprocess.run([*cmd, "dev.terraalpina.terrain.RiverGradeRegression"], check=True)
            subprocess.run([*cmd, "dev.terraalpina.terrain.SeaAudit"], check=True)

if __name__ == "__main__":
    main()
