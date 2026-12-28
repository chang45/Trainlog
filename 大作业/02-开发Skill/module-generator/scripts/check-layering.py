#!/usr/bin/env python3
"""module-generator: 检查分层依赖方向与常见违规。

用法: python check-layering.py [源码根目录]
默认检查 backend1/TrainLog/src/main/java
"""
import os
import re
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "backend1/TrainLog/src/main/java"

RULES = [
    ("controller", r"^import .*\.mapper\.", "Controller 不能直接 import Mapper"),
    ("entity", r"^import org\.springframework\.web", "领域实体不能依赖 Web 层"),
    ("", r"(?m)^\s*@Autowired\b", "禁止 @Autowired 字段注入"),
]

if not os.path.isdir(ROOT):
    sys.exit(f"Source directory not found: {ROOT}")

violations = []

for dirpath, _, files in os.walk(ROOT):
    for fname in files:
        if not fname.endswith(".java"):
            continue
        path = os.path.join(dirpath, fname)
        rel = os.path.relpath(path, ROOT)
        try:
            text = open(path, encoding="utf-8").read()
        except UnicodeDecodeError:
            continue
        for layer, pattern, message in RULES:
            if layer and layer not in rel:
                continue
            if re.search(pattern, text, re.M):
                violations.append(f"{rel}: {message}")
        if "System.out.println" in text:
            violations.append(f"{rel}: 使用 System.out.println，请改用 Slf4J")

if violations:
    print("[FAIL] 发现分层/规范违规:")
    for v in violations:
        print(" -", v)
    sys.exit(1)

print(f"[OK] 分层检查通过: {ROOT}")
