#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""用 Mojang 版本 JSON 组一条启动命令，用于验证 mods 解析是否通过。
用法: python launch_test.py <实例目录> [超时秒数]
"""
import json
import os
import subprocess
import sys
import zipfile
import glob

MC_ROOT = r"D:\Program Files (x86)\Minecraft\.minecraft"
JAVA = r"C:\Users\Administrator\AppData\Roaming\.minecraft\runtime\java-runtime-epsilon\bin\java.exe"


def rules_allow(rules):
    if not rules:
        return True
    allow = False
    for r in rules:
        osname = (r.get("os") or {}).get("name")
        match = osname in (None, "windows")
        if match:
            allow = r.get("action") == "allow"
    return allow


def main():
    inst = os.path.abspath(sys.argv[1])
    timeout = int(sys.argv[2]) if len(sys.argv) > 2 else 90
    name = os.path.basename(inst)
    vjson = os.path.join(inst, name + ".json")
    d = json.load(open(vjson, encoding="utf-8"))

    libs_dir = os.path.join(MC_ROOT, "libraries")
    natives = os.path.join(inst, name + "-natives")
    os.makedirs(natives, exist_ok=True)

    def lib_path(name):
        parts = name.split(":")
        group, artifact, version = parts[0], parts[1], parts[2]
        classifier = parts[3] if len(parts) > 3 else None
        fn = "%s-%s%s.jar" % (artifact, version, ("-" + classifier) if classifier else "")
        return os.path.join(libs_dir, group.replace(".", os.sep), artifact, version, fn)

    cp = []
    for lib in d["libraries"]:
        dl = lib.get("downloads") or {}
        art = dl.get("artifact")
        p = None
        if art and art.get("path"):
            p = os.path.join(libs_dir, art["path"].replace("/", os.sep))
        else:
            p = lib_path(lib["name"])
        if p and os.path.exists(p):
            cp.append(p)
        # 释放 natives
        for cls, c in (dl.get("classifiers") or {}).items():
            if "natives-windows" in cls:
                p = os.path.join(libs_dir, c["path"].replace("/", os.sep))
                if os.path.exists(p):
                    with zipfile.ZipFile(p) as z:
                        for e in z.namelist():
                            if e.lower().endswith((".dll", ".so", ".dylib")):
                                tgt = os.path.join(natives, os.path.basename(e))
                                with z.open(e) as src, open(tgt, "wb") as out:
                                    out.write(src.read())

    client_jar = os.path.join(inst, name + ".jar")
    cp.append(client_jar)

    subst = {
        "${natives_directory}": natives,
        "${launcher_name}": "PCL",
        "${launcher_version}": "2.11",
        "${classpath_separator}": ";",
        "${classpath}": ";".join(cp),
        "${library_directory}": libs_dir,
        "${version_name}": name,
        "${game_directory}": inst,
        "${assets_root}": os.path.join(MC_ROOT, "assets"),
        "${assets_index_name}": d.get("assetIndex", {}).get("id", "30"),
        "${auth_player_name}": "TestPlayer",
        "${auth_uuid}": "00000000000000000000000000000000",
        "${auth_access_token}": "0",
        "${user_type}": "legacy",
        "${version_type}": "release",
        "${clientid}": "0",
        "${auth_xuid}": "0",
        "${resolution_width}": "1280",
        "${resolution_height}": "720",
    }

    args = [JAVA,
            "-Xms1G", "-Xmx3G",
            "-Dfabric.skipMcProvider=false",
            "-Dmixin.debug.verbose=false"]
    for a in d.get("arguments", {}).get("jvm", []):
        if isinstance(a, str):
            for k, v in subst.items():
                a = a.replace(k, v)
            args.append(a)
        elif rules_allow(a.get("rules")):
            vals = a.get("value", [])
            if isinstance(vals, str):
                vals = [vals]
            for v in vals:
                for k, s in subst.items():
                    v = v.replace(k, s)
                args.append(v)

    args.append(d["mainClass"])
    for a in d.get("arguments", {}).get("game", []):
        if isinstance(a, str):
            for k, v in subst.items():
                a = a.replace(k, v)
            args.append(a)
        elif rules_allow(a.get("rules")):
            vals = a.get("value", [])
            if isinstance(vals, str):
                vals = [vals]
            for v in vals:
                for k, s in subst.items():
                    v = v.replace(k, s)
                if v.startswith("--quickPlay") or v.startswith("--demo") or v.startswith("--width") or v.startswith("--height"):
                    continue
                if v == "":
                    continue
                args.append(v)

    log_path = os.path.join(inst, "launch_test_output.log")
    env = dict(os.environ)
    env["JAVA_TOOL_OPTIONS"] = ""
    with open(log_path, "w", encoding="utf-8", errors="replace") as log:
        p = subprocess.Popen(args, cwd=inst, stdout=subprocess.PIPE,
                             stderr=subprocess.STDOUT, text=True,
                             encoding="utf-8", errors="replace", bufsize=1)
        import threading
        killed = False

        def killer():
            nonlocal killed
            try:
                p.wait(timeout=timeout)
            except subprocess.TimeoutExpired:
                killed = True
                p.kill()

        t = threading.Thread(target=killer, daemon=True)
        t.start()
        for line in p.stdout:
            log.write(line)
            log.flush()
        p.wait()
    print("exit code:", p.returncode, "| killed after %.0fs: %s" % (timeout, killed))
    print("log:", log_path)


if __name__ == "__main__":
    main()
