#!/usr/bin/env python3
"""质量门禁：默认结构检查，--run-tests 额外执行隔离单测和前端构建。"""
import argparse
import pathlib
import subprocess
import sys

parser = argparse.ArgumentParser()
parser.add_argument('--run-tests', action='store_true')
args = parser.parse_args()
assignment = pathlib.Path(__file__).resolve().parents[3]
root = assignment.parent
backend = root / 'backend1/TrainLog'
frontend = root / 'frontend'
if not backend.is_dir():
    backend = assignment / '03-源码/backend'
    frontend = assignment / '03-源码/frontend'
checker = assignment / '02-开发Skill/module-generator/scripts/check-layering.py'
subprocess.run([sys.executable, str(checker), str(backend / 'src/main/java')], check=True)
if args.run_tests:
    import shutil
    mvn = shutil.which('mvn') or shutil.which('mvn.cmd')
    npm = shutil.which('npm') or shutil.which('npm.cmd')
    if not mvn or not npm:
        sys.exit('缺少 Maven 或 Node/npm')
    subprocess.run([mvn, '-Dtest=CoachAccessTests,TrainingExerciseMediaTests,RabbitMqConverterTests,DietRecognitionLeaseManagerTests', 'test'], cwd=backend, check=True)
    subprocess.run([npm, 'test'], cwd=frontend, check=True)
    subprocess.run([npm, 'run', 'build'], cwd=frontend, check=True)
