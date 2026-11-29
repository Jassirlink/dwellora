#!/usr/bin/env python3
"""Supplemental source compilation using the exact last-resolved Gradle classpath.

Requires a previous successful Gradle sync/build and its lint model. This checks Kotlin,
Compose and serialization compilation; it does not run KSP, dexing, resource linking,
lint or instrumentation and is not a substitute for a full Gradle build.
"""
from pathlib import Path
import os
import argparse
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile
import re

parser=argparse.ArgumentParser()
parser.add_argument('--android-tests',action='store_true')
args=parser.parse_args()
root = Path(__file__).resolve().parent.parent
cache = Path.home() / '.gradle/caches/modules-2/files-2.1'
version = '2.4.21'
def jar(group, artifact, ver):
    return str(next((cache / group / artifact / ver).glob(f'*/{artifact}-{ver}.jar')))

stdlib = jar('org.jetbrains.kotlin', 'kotlin-stdlib', version)
coroutines = jar('org.jetbrains.kotlinx', 'kotlinx-coroutines-core-jvm', '1.11.0')
compiler = os.pathsep.join([
    jar('org.jetbrains.kotlin', 'kotlin-compiler-embeddable', version),
    jar('org.jetbrains.kotlin', 'kotlin-script-runtime', version),
    jar('org.jetbrains.kotlin', 'kotlin-build-tools-api', version),
    jar('org.jetbrains.kotlin', 'kotlin-daemon-embeddable', version),
    jar('org.jetbrains.kotlin', 'kotlin-reflect', '1.6.10'),
    jar('org.jetbrains.intellij.deps', 'trove4j', '1.0.20200330'),
    jar('org.jetbrains', 'annotations', '13.0'), stdlib, coroutines])
model = root / 'app/build/intermediates/incremental/lintAnalyzeDebug'
classpath = ET.parse(model / 'module.xml').getroot().attrib['bootClassPath'].split(os.pathsep)
for lib in ET.parse(model / 'debug-artifact-libraries.xml').getroot():
    classpath.extend(lib.attrib.get('jars', '').split(os.pathsep))
for artifact in ET.parse(model / 'debug.xml').getroot().findall('artifact'):
    classpath.extend(str(root / 'app' / p) for p in artifact.attrib.get('classOutputs', '').split(os.pathsep))
# Newly added cached AARs can be checked before the next IDE sync regenerates its model.
exif_version = re.search(r'^exif = "([^"]+)"', (root / 'gradle/libs.versions.toml').read_text(), re.M).group(1)
exif_aar = next((cache / 'androidx.exifinterface/exifinterface' / exif_version).glob('*/*.aar'))
exif_classes = root / 'build/supplemental-dependencies/exifinterface.jar'
exif_classes.parent.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(exif_aar) as archive:
    exif_classes.write_bytes(archive.read('classes.jar'))
classpath.append(str(exif_classes))
classpath = [p for p in classpath if p and Path(p).exists()]
output = root / 'build/supplemental-kotlin-classes'
if output.exists(): shutil.rmtree(output)
output.mkdir(parents=True, exist_ok=True)
sources = sorted((root / 'app/src/main/java').rglob('*.kt'))
java_home = Path(os.environ.get('JAVA_HOME', '/Applications/Android Studio.app/Contents/jbr/Contents/Home'))
subprocess.run([str(java_home / 'bin/java'), '-Xmx2g', '-cp', compiler,
    'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler', '-no-stdlib', '-no-reflect', '-jvm-target', '21',
    '-Xplugin=' + jar('org.jetbrains.kotlin', 'kotlin-serialization-compiler-plugin-embeddable', version),
    '-Xplugin=' + jar('org.jetbrains.kotlin', 'kotlin-compose-compiler-plugin-embeddable', version),
    '-classpath', os.pathsep.join(classpath), '-d', str(output), *map(str, sources)], check=True)
print(f'All {len(sources)} Kotlin sources compiled against the resolved Android classpath.')

if args.android_tests:
    test_model = root / 'app/build/intermediates/android_test_lint_model/debug/generateDebugAndroidTestLintModel'
    test_classpath = [str(output), *classpath]
    for lib in ET.parse(test_model / 'debug-artifact-libraries.xml').getroot():
        test_classpath.extend(lib.attrib.get('jars', '').split(os.pathsep))
    test_output=root / 'build/supplemental-android-test-classes'
    if test_output.exists(): shutil.rmtree(test_output)
    test_output.mkdir(parents=True,exist_ok=True)
    test_sources=sorted((root / 'app/src/androidTest/java').rglob('*.kt'))
    subprocess.run([str(java_home / 'bin/java'), '-Xmx2g', '-cp', compiler,
        'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler', '-no-stdlib', '-no-reflect', '-jvm-target', '21',
        '-Xplugin=' + jar('org.jetbrains.kotlin', 'kotlin-compose-compiler-plugin-embeddable', version),
        '-classpath', os.pathsep.join(p for p in test_classpath if p and Path(p).exists()),
        '-d', str(test_output), *map(str,test_sources)],check=True)
    print(f'All {len(test_sources)} Android test source files compiled. Tests have not been executed by this check.')
