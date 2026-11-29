#!/usr/bin/env python3
"""Run the real pure-Kotlin JUnit suite using cached jars when Gradle cannot start.

No substitutes for production classes are generated. This is supplemental verification;
it does not replace the Android Gradle, KSP, lint or device test gates.
"""
from pathlib import Path
import argparse
import os
import subprocess
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument("--cache", type=Path, default=Path.home() / ".gradle/caches/modules-2/files-2.1")
args = parser.parse_args()
root = Path(__file__).resolve().parent.parent

def jar(group, artifact, version):
    matches = sorted((args.cache / group / artifact / version).glob(f"*/{artifact}-{version}.jar"))
    if not matches:
        raise SystemExit(f"Missing cached artifact: {group}:{artifact}:{version}. Run Gradle with network access first.")
    return str(matches[0])

compiler_version = "2.4.21"
stdlib = jar("org.jetbrains.kotlin", "kotlin-stdlib", compiler_version)
coroutines = jar("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.11.0")
annotations = jar("org.jetbrains", "annotations", "13.0")
junit = jar("junit", "junit", "4.13.2")
hamcrest = jar("org.hamcrest", "hamcrest-core", "1.3")
inject = jar("javax.inject", "javax.inject", "1")
compiler = os.pathsep.join([
    jar("org.jetbrains.kotlin", "kotlin-compiler-embeddable", compiler_version),
    jar("org.jetbrains.kotlin", "kotlin-script-runtime", compiler_version),
    jar("org.jetbrains.kotlin", "kotlin-reflect", "1.6.10"),
    jar("org.jetbrains.intellij.deps", "trove4j", "1.0.20200330"),
    jar("org.jetbrains.kotlin", "kotlin-build-tools-api", compiler_version),
    jar("org.jetbrains.kotlin", "kotlin-daemon-embeddable", compiler_version),
    stdlib, coroutines, annotations,
])
serialization = [jar("org.jetbrains.kotlinx", "kotlinx-serialization-core-jvm", "1.8.1"),
                 jar("org.jetbrains.kotlinx", "kotlinx-serialization-json-jvm", "1.8.1")]
plugin = jar("org.jetbrains.kotlin", "kotlin-serialization-compiler-plugin-embeddable", compiler_version)
classpath = os.pathsep.join([stdlib, coroutines, annotations, junit, hamcrest, inject, *serialization])
sources = sorted((root / "app/src/main/java/com/dwellora/app/feature").glob("*/domain/*.kt"))
tests = sorted((root / "app/src/test/java/com/dwellora/app/feature").rglob("*Test.kt"))
sources += tests
suites = []
for test in tests:
    package = next(line.removeprefix("package ").strip() for line in test.read_text().splitlines() if line.startswith("package "))
    suites.append(package + "." + test.stem)
java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
with tempfile.TemporaryDirectory(prefix="dwellora-tests-") as output:
    subprocess.run([java, "-cp", compiler, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
        "-no-stdlib", "-no-reflect", "-jvm-target", "21", "-Xplugin=" + plugin, "-classpath", classpath,
        "-d", output, *map(str, sources)], check=True)
    subprocess.run([java, "-cp", output + os.pathsep + classpath, "org.junit.runner.JUnitCore", *suites], check=True)
