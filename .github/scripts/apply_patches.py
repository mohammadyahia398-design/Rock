import os
import sys
import zipfile
from pathlib import Path

ROOT = Path.cwd().resolve()
PATCH_DIR = ROOT / "patches"
LIST = Path("/tmp/patched_files.txt")


def set_output(key, value):
    path = os.environ.get("GITHUB_OUTPUT")
    if path:
        with open(path, "a") as f:
            f.write(f"{key}={value}\n")


zips = sorted(PATCH_DIR.glob("*.zip")) if PATCH_DIR.is_dir() else []
root_zip = ROOT / "patch.zip"
if root_zip.is_file():
    zips.append(root_zip)
if not zips:
    print("No patch zip found in patches/ or root")
    set_output("applied", "false")
    sys.exit(0)

written = []
for z in zips:
    print(f"== {z.name}")
    try:
        zf = zipfile.ZipFile(z)
    except zipfile.BadZipFile:
        print(f"ERROR: {z.name} is not a valid zip")
        sys.exit(1)
    with zf:
        for info in zf.infolist():
            name = info.filename
            if info.is_dir() or name.startswith("__MACOSX") or name.endswith(".DS_Store"):
                continue
            target = (ROOT / name).resolve()
            if ROOT not in target.parents:
                print(f"ERROR: unsafe path: {name}")
                sys.exit(1)
            rel = target.relative_to(ROOT).as_posix()
            if rel.startswith(".git/"):
                print(f"ERROR: forbidden path: {rel}")
                sys.exit(1)
            status = "modified" if target.exists() else "new"
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(zf.read(info))
            written.append(rel)
            print(f"  {status}: {rel}")
    z.unlink()

LIST.write_text("\n".join(written) + "\n")
set_output("applied", "true")
print(f"Applied {len(written)} files")
