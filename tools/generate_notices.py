#!/usr/bin/env python3
"""Generate an offline dependency notice inventory from the last resolved Android lint model.
Includes development-only tooling when using a debug model; licences come from published POMs.
Embedded licence/NOTICE files are retained verbatim and deduplicated by content.
"""
from pathlib import Path
from zipfile import ZipFile, BadZipFile
from io import BytesIO
import argparse
import hashlib
import re
import xml.etree.ElementTree as ET

parser=argparse.ArgumentParser()
parser.add_argument('--model',type=Path)
args=parser.parse_args()
root=Path(__file__).resolve().parent.parent
model=args.model or root/'app/build/intermediates/incremental/lintAnalyzeDebug/debug-artifact-libraries.xml'
cache=Path.home()/'.gradle/caches/modules-2/files-2.1'
ns={'m':'http://maven.apache.org/POM/4.0.0'}
entries=[];texts={};missing=[]
apache=('Apache License 2.0','https://www.apache.org/licenses/LICENSE-2.0')
for library in ET.parse(model).getroot():
    coordinate=library.attrib.get('resolved',library.attrib['name']).split('@')[0]
    parts=coordinate.split(':')
    if len(parts)!=3:continue
    group,artifact,version=parts
    directory=cache/group/artifact/version
    poms=sorted(directory.glob('*/*.pom'))
    licenses=[];url=''
    if poms:
        document=ET.parse(poms[0]).getroot()
        url=document.findtext('m:url',default='',namespaces=ns)
        licenses=[(item.findtext('m:name',default='',namespaces=ns),item.findtext('m:url',default='',namespaces=ns)) for item in document.findall('m:licenses/m:license',ns)]
    if not licenses:
        if group.startswith('androidx.'):
            licenses=[apache];url='https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt'
        elif group in ('javax.inject','jakarta.inject'):
            licenses=[apache];url='https://javax-inject.github.io/javax-inject/' if group=='javax.inject' else 'https://github.com/jakartaee/inject'
        elif group=='com.google.guava':
            licenses=[apache];url='https://github.com/google/guava'
        elif group=='com.google.code.findbugs' and artifact=='jsr305':
            licenses=[('BSD 3-Clause (JSR-305 reference implementation)','https://chromium.googlesource.com/external/jsr-305/+/fdfdc61084f5084c0ea2fd344c3840c4bda3e893/ri/LICENSE')]
        else:missing.append(coordinate)
    entries.append((coordinate,licenses,url))
    def collect(archive):
        for info in archive.infolist():
            if info.is_dir() or info.file_size>200_000:continue
            if not re.search(r'(^|/)(LICENSE|NOTICE|COPYING)([._-].*)?$',info.filename,re.I):continue
            raw=archive.read(info)
            if b'\0' in raw:continue
            content=raw.decode('utf-8',errors='replace').strip()
            if not content:continue
            digest=hashlib.sha256(content.encode()).hexdigest()
            record=texts.setdefault(digest,{'text':content,'sources':[]})
            record['sources'].append(coordinate+' / '+info.filename)
    for artifact_file in sorted(directory.glob('*/*')):
        if artifact_file.suffix not in ('.jar','.aar') or 'sources' in artifact_file.name or 'javadoc' in artifact_file.name:continue
        try:
            with ZipFile(artifact_file) as archive:
                collect(archive)
                if artifact_file.suffix=='.aar' and 'classes.jar' in archive.namelist():
                    with ZipFile(BytesIO(archive.read('classes.jar'))) as classes:collect(classes)
        except BadZipFile:pass
for notice in sorted((root/'tools/notice_overrides').glob('*.txt')):
    content=notice.read_text().strip()
    texts[hashlib.sha256(content.encode()).hexdigest()]={'text':content,'sources':[notice.name+' / upstream licence supplement']}
lines=['DWELLORA — THIRD-PARTY NOTICES','',
    'Generated from the pinned resolved Android dependencies. The debug inventory also includes development tooling.',
    'Original Dwellora geometry, Canvas branding and UI are authored in this project. No downloaded furniture/photo assets are bundled.',
    'Google ARCore is subject to its Additional Terms of Service, Google APIs Terms of Service and the current Google Terms/Privacy Policy.',
    'https://developers.google.com/ar/develop/terms','https://policies.google.com/terms','https://policies.google.com/privacy','',
    'DEPENDENCY INVENTORY','']
for coordinate,licenses,url in sorted(set((c,tuple(l),u)for c,l,u in entries)):
    lines.append(coordinate)
    if licenses:
        lines.extend('  '+name+' — '+link for name,link in licenses)
    else:lines.append('  Licence metadata not declared in the cached POM; consult upstream distribution.')
    if url:lines.append('  Project: '+url)
    lines.append('')
lines.extend(['EMBEDDED LICENCE AND NOTICE TEXTS',''])
for record in texts.values():
    lines.extend(['Sources: '+', '.join(sorted(set(record['sources']))),'',record['text'],'','────────────────────────────────────────',''])
output=root/'app/src/main/assets/third_party_notices.txt'
output.parent.mkdir(parents=True,exist_ok=True)
output.write_text('\n'.join(lines)+'\n')
print(f'{len(entries)} dependencies; {len(texts)} distinct embedded licence/NOTICE texts; {len(missing)} unresolved licence entries after upstream supplements.')
if missing:print('\n'.join(missing))
print(output)
