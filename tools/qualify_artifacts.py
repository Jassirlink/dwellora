#!/usr/bin/env python3
"""Inspect real build artifacts, test reports, native ELF alignment and merged APK permissions.
Does not substitute for physical AR, GPU profiling, signing or store qualification.
"""
from pathlib import Path
from zipfile import ZipFile
from datetime import datetime, timezone
import hashlib
import json
import re
import struct
import subprocess
import xml.etree.ElementTree as ET

root=Path(__file__).resolve().parent.parent
sdk_line=next(line for line in (root/'local.properties').read_text().splitlines() if line.startswith('sdk.dir='))
sdk=Path(sdk_line.split('=',1)[1].replace('\\ ', ' '))
build_tools=max((sdk/'build-tools').iterdir(),key=lambda p:tuple(int(v)for v in re.findall(r'\d+',p.name)))
def elf(data):
    if data[:4]!=b'\x7fELF':raise ValueError('Native library has no ELF header')
    bits={1:32,2:64}[data[4]];endian='<'if data[5]==1 else '>'
    if bits==64:
        offset=struct.unpack_from(endian+'Q',data,32)[0]
        size,count=struct.unpack_from(endian+'HH',data,54)
    else:
        offset=struct.unpack_from(endian+'I',data,28)[0]
        size,count=struct.unpack_from(endian+'HH',data,42)
    loads=[]
    for i in range(count):
        values=struct.unpack_from(endian+('IIQQQQQQ'if bits==64 else 'IIIIIIII'),data,offset+i*size)
        if values[0]!=1:continue
        position,address,alignment=(values[2],values[3],values[7])if bits==64 else(values[1],values[2],values[7])
        loads.append({'alignment':alignment,'compatible_16k':alignment>=16384 and position%16384==address%16384})
    return {'bits':bits,'load_segments':loads,'compatible_16k':bool(loads)and all(s['compatible_16k']for s in loads)}

def artifact(path,apk=False):
    if not path.exists():raise FileNotFoundError(path)
    data=path.read_bytes()
    result={'path':str(path.relative_to(root)),'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest(),'native_libraries':[]}
    with ZipFile(path)as archive:
        for name in archive.namelist():
            if name.endswith('.so'):
                result['native_libraries'].append({'name':name,**elf(archive.read(name))})
    required=[item for item in result['native_libraries']if item['bits']==64]
    result['all_64bit_libraries_16k']=bool(required)and all(item['compatible_16k']for item in required)
    if apk:
        alignment=subprocess.run([str(build_tools/'zipalign'),'-c','-P','16','4',str(path)],capture_output=True,text=True)
        result['zipalign_16k']=alignment.returncode==0
        if alignment.returncode:result['zipalign_output']=(alignment.stdout+alignment.stderr)[-1000:]
    return result

def apk_path(variant):
    directory=root/f'app/build/outputs/apk/{variant}'
    metadata=json.loads((directory/'output-metadata.json').read_text())
    elements=metadata['elements']
    if len(elements)!=1:raise ValueError('Artifact qualification expects one universal APK')
    name=elements[0]['outputFile']
    if Path(name).name!=name:raise ValueError('APK metadata must name a local file')
    return directory/name

debug_apk=apk_path('debug');release_apk=apk_path('release')
report={'generated_at':datetime.now(timezone.utc).isoformat(),'qualification_scope':'Local build/emulator and static artifact checks; physical AR and real-device frame times unqualified.'}
report['debug_apk']=artifact(debug_apk,True)
report['release_apk']=artifact(release_apk,True)
report['release_bundle']=artifact(root/'app/build/outputs/bundle/release/app-release.aab')
signature=subprocess.run([str(build_tools/'apksigner'),'verify',str(release_apk)],capture_output=True,text=True)
report['release_signature_verified']=signature.returncode==0
report['permissions']={}
for variant,path in [('debug',debug_apk),('release',release_apk)]:
    permissions=subprocess.run([str(build_tools/'aapt2'),'dump','permissions',str(path)],check=True,capture_output=True,text=True).stdout
    report['permissions'][variant]=re.findall(r"uses-permission[^:]*: name='([^']+)'",permissions)
report['internet_permission_absent']=all('android.permission.INTERNET'not in values for values in report['permissions'].values())
report['unit_tests']={'tests':0,'failures':0,'errors':0,'skipped':0}
for path in (root/'app/build/test-results/testDebugUnitTest').glob('TEST-*.xml'):
    suite=ET.parse(path).getroot()
    for key in report['unit_tests']:report['unit_tests'][key]+=int(suite.attrib.get(key,0))
text=(root/'app/build/reports/emulator-instrumentation.txt').read_text()
match=re.search(r'OK \((\d+) tests\)',text)
report['emulator_tests']={'passed':bool(match)and 'FAILURES!!!'not in text,'tests':int(match.group(1))if match else None}
report['lint']={}
for variant in ['debug','release']:
    sarif=json.loads((root/f'app/build/reports/lint-results-{variant}.sarif').read_text())
    results=[item for run in sarif['runs']for item in run.get('results',[])]
    report['lint'][variant]={'errors':sum(item.get('level')=='error'for item in results),'warnings':sum(item.get('level')=='warning'for item in results)}
report['passes_automated_checks']=all(item['all_64bit_libraries_16k']for key,item in report.items()if key in ('debug_apk','release_apk','release_bundle'))and report['debug_apk']['zipalign_16k']and report['release_apk']['zipalign_16k']and report['internet_permission_absent']and report['unit_tests']['tests']>0 and not(report['unit_tests']['failures']or report['unit_tests']['errors'])and report['emulator_tests']['passed']and all(item['errors']==0 for item in report['lint'].values())
output=root/'build/reports/artifact-qualification.json';output.parent.mkdir(parents=True,exist_ok=True)
output.write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps({key:report[key]for key in ['passes_automated_checks','unit_tests','emulator_tests','lint','permissions']},indent=2))
print(output)
if not report['passes_automated_checks']:raise SystemExit(1)
