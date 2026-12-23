import shutil
import sys
import zipfile
from pathlib import Path


def main():
    built = Path(sys.argv[1])
    original = Path(sys.argv[2])
    out = Path(sys.argv[3])
    print("built", built, "original", original, "out", out, flush=True)
    with zipfile.ZipFile(built) as src, zipfile.ZipFile(original) as orig, \
            zipfile.ZipFile(out, "w", compression=zipfile.ZIP_DEFLATED, allowZip64=True) as dst:
        existing = set(src.namelist())
        for info in src.infolist():
            if info.is_dir():
                dst.writestr(info, b"")
                continue
            with src.open(info) as reader, dst.open(info, "w") as writer:
                shutil.copyfileobj(reader, writer, length=1024 * 1024)
        added_assets = 0
        added_libs = 0
        for info in orig.infolist():
            name = info.filename
            if name in existing:
                continue
            if not (name.startswith("assets/") or name.startswith("lib/arm64-v8a/")):
                continue
            if info.is_dir():
                continue
            # Stored entries keep the one-gigabyte runtime image copy cheap and
            # avoid recompressing already-compressed .deb and tar payloads.
            cloned = zipfile.ZipInfo(name, date_time=info.date_time)
            cloned.compress_type = zipfile.ZIP_STORED
            cloned.external_attr = info.external_attr
            cloned.internal_attr = info.internal_attr
            cloned.create_system = info.create_system
            cloned.extra = b""
            cloned.comment = info.comment
            with orig.open(info) as reader, dst.open(cloned, "w") as writer:
                shutil.copyfileobj(reader, writer, length=1024 * 1024)
            if name.startswith("assets/"):
                added_assets += 1
            else:
                added_libs += 1
        print("added assets", added_assets, "libs", added_libs, flush=True)
    print("output size", out.stat().st_size, flush=True)


if __name__ == "__main__":
    main()
