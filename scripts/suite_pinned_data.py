#!/usr/bin/env python3
"""Stage exact pinned mm-data blobs and derived ZIPs for suite builds.

Never read a working-tree data file. The ordinary mm-data Gradle ZIP tasks and
consumer staging paths remain in use outside suite builds.
"""

import argparse
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "gradle"))
from suite_archive_verifier import (  # noqa: E402
    DATA_RULES, DEFAULT_PORTRAIT, GENERATED, PORTRAITS, pinned_tree, portable_path, require,
    safe_zip_name, verify_zip_contents,
)


def copy_blobs(repo, blobs, open_output):
    """Stream regular Git blobs in stable order, without checkout or archive filters."""
    child = subprocess.Popen(["git", "-C", str(repo), "cat-file", "--batch"],
                             stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                             stderr=subprocess.PIPE)
    try:
        for name, oid in sorted(blobs.items()):
            child.stdin.write((oid + "\n").encode("ascii"))
            child.stdin.flush()
            header = child.stdout.readline()
            match = re.fullmatch(rb"([0-9a-f]{40}) blob ([0-9]+)\n", header)
            if not match or match.group(1).decode("ascii") != oid:
                raise ValueError(f"invalid Git blob response for {name}")
            remaining = int(match.group(2))
            with open_output(name) as output:
                while remaining:
                    chunk = child.stdout.read(min(1024 * 1024, remaining))
                    if not chunk:
                        raise ValueError(f"truncated Git blob: {name}")
                    output.write(chunk)
                    remaining -= len(chunk)
            if child.stdout.read(1) != b"\n":
                raise ValueError(f"invalid Git blob terminator: {name}")
        child.stdin.close()
        if child.wait() != 0:
            raise ValueError(f"Git cat-file failed: {child.stderr.read().decode(errors='replace')}")
    finally:
        if child.poll() is None:
            child.kill()
            child.wait()
        child.stdin.close()
        child.stdout.close()
        child.stderr.close()


def portrait_blobs(repo, pin, version):
    # A release line can require a specific supplemental tree. Never collect arbitrary nested images.
    line = version.rsplit(".", 1)[0]
    supplemental = DATA_RULES["MekHQ"]["supplementalPortraitTrees"].get(line)
    prefixes = [PORTRAITS]
    try:
        blobs = pinned_tree(repo, pin)
        if supplemental is not None:
            trees = subprocess.run(["git", "-C", str(repo), "ls-tree", "-rdz", pin, "--", "data"],
                                   capture_output=True, check=True).stdout
            header = f"040000 tree {supplemental}\t".encode("ascii")
            suffix = ("/" + PORTRAITS.rstrip("/")).encode("ascii")
            matches = [entry.split(b"\t", 1)[1].decode("utf-8") + "/"
                       for entry in trees.split(b"\0")
                       if entry.startswith(header) and entry.endswith(suffix)]
            require(len(matches) == 1, f"missing or ambiguous supplemental portrait tree for {line}")
            prefixes.extend(matches)
    except subprocess.CalledProcessError as error:
        raise ValueError("unavailable pinned portrait tree") from error
    require(DEFAULT_PORTRAIT in blobs, "missing pinned default portrait")
    members = {}
    paths = {}
    # Reserve the placeholder even though it is never written to the pack.
    portable_path(DEFAULT_PORTRAIT, False, paths, raw_name_length=len(DEFAULT_PORTRAIT))
    for prefix in prefixes:
        before = len(members)
        for name, oid in blobs.items():
            if not name.startswith(prefix) or name == DEFAULT_PORTRAIT:
                continue
            member = PORTRAITS + name[len(prefix):]
            safe_zip_name(member)
            portable_path(member, False, paths, raw_name_length=len(member.encode("utf-16-le")) // 2)
            require(member.lower().endswith((".gif", ".png", ".jpg", ".jpeg", ".webp"))
                    and not re.search(r'[\x00-\x1f<>"|?*]', member),
                    f"unexpected portrait path: {name}")
            members[member] = oid
        require(len(members) > before, f"empty pinned portrait set: {prefix}")
    return members


def verify_portraits(path, members):
    require(0 < path.stat().st_size < 2 * 1024**3, "portrait pack outside release asset size limit")
    try:
        verify_zip_contents(path, members, PORTRAITS, allow_directories=False)
    except zipfile.BadZipFile as error:
        raise ValueError("invalid portrait pack") from error


def prepare_portraits(repo, pin, destination, version):
    members = portrait_blobs(repo, pin, version)
    # The images are already compressed. Stored entries keep the bytes reproducible.
    with zipfile.ZipFile(destination, "x") as archive:
        def output(name):
            info = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            return archive.open(info, "w")

        copy_blobs(repo, members, output)
    verify_portraits(destination, members)


def prepare(repo, pin, destination):
    repo, destination = Path(repo), Path(destination)
    blobs = pinned_tree(repo, pin)
    destination.parent.mkdir(parents=True, exist_ok=True)
    temporary = Path(tempfile.mkdtemp(prefix="pinned-data-", dir=destination.parent))

    def output(name):
        parts = name.split("/")
        if (not all(part and part not in (".", "..") for part in parts)
                or parts[0] != "data" or "\\" in name or "\x00" in name
                or name in GENERATED):
            raise ValueError(f"unsafe or generated pinned data path: {name}")
        target = temporary.joinpath(*parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        return target.open("wb")

    try:
        copy_blobs(repo, blobs, output)
        for output_name, prefix in GENERATED.items():
            target = temporary / "generated" / output_name
            target.parent.mkdir(parents=True, exist_ok=True)
            with zipfile.ZipFile(target, "w", compression=zipfile.ZIP_DEFLATED,
                                 allowZip64=True) as archive:
                for name in sorted(blobs):
                    if not name.startswith(prefix):
                        continue
                    member = name[len(prefix):]
                    # Exactly the mm-data unitFilesZip top-level exclude rules.
                    if (prefix == "data/mekfiles/" and "/" not in member
                            and member.endswith((".txt", ".xml", ".cache"))):
                        continue
                    info = zipfile.ZipInfo(member, (1980, 1, 1, 0, 0, 0))
                    info.compress_type = zipfile.ZIP_DEFLATED
                    info.external_attr = 0o100644 << 16
                    with (temporary / name).open("rb") as source, archive.open(info, "w") as sink:
                        shutil.copyfileobj(source, sink, 1024 * 1024)
        if destination.exists():
            shutil.rmtree(destination)
        temporary.rename(destination)
    finally:
        shutil.rmtree(temporary, ignore_errors=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--data-repo", required=True)
    parser.add_argument("--pin", required=True)
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    try:
        prepare(args.data_repo, args.pin, args.output)
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        print(f"suite pinned data preparation failed: {error}", file=sys.stderr)
        sys.exit(1)
