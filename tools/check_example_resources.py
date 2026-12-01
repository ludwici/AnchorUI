#!/usr/bin/env python3
"""Ensure optional example assets are absent from every built JAR."""
from pathlib import Path
from zipfile import ZipFile

packs = Path("examples/resourcepack")
archives = sorted(Path("build/libs").glob("*.jar"))
if not archives:
    raise SystemExit("No built JARs found")

example_assets = {
    file.relative_to(pack).as_posix()
    for pack in packs.iterdir()
    if pack.is_dir() and (pack / "pack.mcmeta").is_file()
    for file in (pack / "assets").rglob("*")
    if file.is_file()
}
if not example_assets:
    raise SystemExit("No example assets found")

for archive in archives:
    with ZipFile(archive) as jar:
        names = set(jar.namelist())
    leaked = sorted(example_assets & names)
    if leaked:
        raise SystemExit(f"{archive}: example assets included: {', '.join(leaked)}")
    print(f"{archive}: no example assets")
