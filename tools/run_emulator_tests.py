#!/usr/bin/env python3
"""Run real instrumentation on one explicitly selected emulator.

Useful when AGP 9.5.2's --serial filter throws UnsupportedOperationException.
Does not clear app data and deliberately refuses physical-device serials.
"""
import argparse
import os
from pathlib import Path
import re
import subprocess

parser = argparse.ArgumentParser()
parser.add_argument('--serial', required=True)
parser.add_argument('--adb', type=Path)
args = parser.parse_args()
if not re.fullmatch(r'emulator-\d+', args.serial):
    parser.error('Only explicitly selected emulator serials are accepted.')
root = Path(__file__).resolve().parent.parent
sdk = Path(os.environ.get('ANDROID_HOME', os.environ.get('ANDROID_SDK_ROOT', str(Path.home() / 'Library/Android/sdk'))))
adb = args.adb or sdk / 'platform-tools/adb'
def run(*arguments):
    result = subprocess.run([str(adb), '-s', args.serial, *map(str, arguments)],
                            text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    print(result.stdout, flush=True)
    result.check_returncode()
    return result.stdout

if run('get-state').strip() != 'device':
    raise SystemExit('The selected emulator is unavailable.')
run('install', '-r', '-t', root / 'app/build/outputs/apk/debug/app-debug.apk')
run('install', '-r', '-t', root / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
output = run('shell', 'am', 'instrument', '-w', '-r',
             'com.dwellora.app.test/androidx.test.runner.AndroidJUnitRunner')
report = root / 'app/build/reports/emulator-instrumentation.txt'
report.parent.mkdir(parents=True, exist_ok=True)
report.write_text(output)
if 'FAILURES!!!' in output or 'INSTRUMENTATION_FAILED' in output or not re.search(r'OK \(\d+ tests?\)', output):
    raise SystemExit(f'Instrumentation failed. See {report}')
print(f'Emulator instrumentation passed. Report: {report}', flush=True)
