#!/usr/bin/env python3
"""构建后在 CI 里回写 version.json，供应用内自动更新使用。

用法：python3 tools/write_version.py <versionName> <versionCode> "<changelog>"
"""
import json
import sys
import io

APK_URL = ("https://github.com/mm251662887-sl/PandaTVLauncher"
           "/releases/latest/download/PandaTVLauncher-latest.apk")


def main():
    if len(sys.argv) < 3:
        print("usage: write_version.py <versionName> <versionCode> [changelog]")
        return 2
    ver = sys.argv[1]
    code = int(sys.argv[2])
    changelog = sys.argv[3] if len(sys.argv) > 3 else "常规更新"
    data = {
        "versionCode": code,
        "versionName": ver,
        "apkUrl": APK_URL,
        "changelog": changelog,
    }
    io.open("version.json", "w", encoding="utf-8").write(
        json.dumps(data, ensure_ascii=False, indent=2))
    print("version.json ->", data)
    return 0


if __name__ == "__main__":
    sys.exit(main())