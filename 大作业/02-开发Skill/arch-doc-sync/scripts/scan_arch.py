#!/usr/bin/env python3
"""arch-doc-sync: 扫描 Controller 目录，生成模块/接口清单 Markdown。

用法: python scan_arch.py [controller 目录]
"""
import os
import re
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "backend1/TrainLog/src/main/java/org/examplexxx/trainlog/controller"

if not os.path.isdir(ROOT):
    print(f"目录不存在: {ROOT}")
    sys.exit(1)

rows = []
for fname in sorted(os.listdir(ROOT)):
    if not fname.endswith("Controller.java"):
        continue
    path = os.path.join(ROOT, fname)
    text = open(path, encoding="utf-8").read()
    mapping = re.search(r'@RequestMapping\("([^"]+)"\)', text)
    endpoints = re.findall(r'@(Get|Post|Put|Delete|Patch)Mapping', text)
    rows.append((fname[:-5], mapping.group(1) if mapping else "-", len(endpoints)))

print("| Controller | 基础路径 | 接口数 |")
print("| --- | --- | --- |")
for name, base, count in rows:
    print(f"| {name} | `{base}` | {count} |")
print(f"\n共 {len(rows)} 个 Controller，{sum(r[2] for r in rows)} 个接口")
