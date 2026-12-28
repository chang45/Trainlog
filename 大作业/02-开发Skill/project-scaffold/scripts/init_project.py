#!/usr/bin/env python3
"""project-scaffold: 初始化 TrainLog 分层包结构。"""
import os
import sys

PACKAGE = "org/examplexxx/trainlog"
LAYERS = [
    "controller", "service", "service/impl", "mapper", "entity", "dto", "vo",
    "enums", "constant", "config", "interceptor", "aspect", "exception",
    "result", "utils", "mq", "websocket", "task", "properties",
]

def main():
    target = sys.argv[1] if len(sys.argv) > 1 else "."
    java_root = os.path.join(target, "src", "main", "java", PACKAGE)
    for layer in LAYERS:
        os.makedirs(os.path.join(java_root, layer), exist_ok=True)
    os.makedirs(os.path.join(target, "src", "main", "resources", "mapper"), exist_ok=True)
    print(f"[OK] 分层目录已生成: {java_root}")
    print(f"[OK] 共 {len(LAYERS)} 层: {', '.join(LAYERS)}")

if __name__ == "__main__":
    main()
