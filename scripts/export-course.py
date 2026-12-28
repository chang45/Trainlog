#!/usr/bin/env python3
"""从已整理的大作业目录生成课程 ZIP；不复制本地环境、依赖和缓存。"""
from pathlib import Path
import zipfile

root = Path(__file__).resolve().parents[1]
source = root / '大作业'
destination = root / '提交成果'
name = 's26051403_刘文杰_TrainLog'
required = [
    '00-提交清单.md', '01-架构设计文档/架构设计说明书.pdf',
    '03-源码/README.md', '03-源码/docker-compose.yml', '03-源码/docs/api/openapi.yaml',
    '04-演示/答辩PPT.pdf', '04-演示/部署验证.md', '05-附录/选题申报表.pdf',
]
for item in required:
    if not (source / item).is_file():
        raise SystemExit(f'交付物缺失: {item}')

screens = list((source / '04-演示/screenshots').glob('*.png'))
if len(screens) < 12:
    raise SystemExit('真实截图不足12张')

# 当前缺少最终本人口播与在线地址；命名明确为预提交版本。
destination.mkdir(exist_ok=True)
archive = destination / (name + '_预提交.zip')
exclude_dirs = {'.git', '.tools', '.idea', '.vscode', 'node_modules', 'target', 'dist', 'logs', '__pycache__'}
exclude_names = {'.env', 'application-dev.yml', 'application-local.yml'}
count = 0
with zipfile.ZipFile(archive, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=6) as z:
    for f in sorted(source.rglob('*')):
        if not f.is_file(): continue
        rel = f.relative_to(source)
        if any(p in exclude_dirs for p in rel.parts): continue
        if f.name in exclude_names or (f.name.startswith('.env.') and f.name != '.env.example'): continue
        if f.name.endswith(('.inspect.ndjson', '.log', '.iml', '.class', '.key', '.pem', '.p12', '.jks', '.pyc')): continue
        z.write(f, f'{name}/{rel.as_posix()}')
        count += 1
with zipfile.ZipFile(archive) as z:
    if z.testzip() is not None: raise SystemExit('ZIP CRC 验证失败')
    assert all(n.startswith(name+'/') for n in z.namelist())
print(f'{archive} | {count} 文件 | {archive.stat().st_size/1024/1024:.2f} MiB | CRC 验证通过')
