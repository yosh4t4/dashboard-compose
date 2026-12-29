#!/bin/bash
# Runs the unit tests and builds the release APK. Prints only errors and the results.
cd "$(dirname "$0")/.."; ./gradlew --console=plain --continue :app:testDebugUnitTest :app:assembleRelease 2>&1 | grep -E '^e: |^w: |BUILD|Execution failed|R8|rror:' | sed "s#file://.*/kotlin/##" | cut -c1-260 | sort -u | head -40
status=${PIPESTATUS[0]}
python3 - <<'P'
import glob,xml.etree.ElementTree as E
for f in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    r=E.parse(f).getroot(); print(r.get('name'),'tests',r.get('tests'),'failures',r.get('failures'),'errors',r.get('errors'))
    for c in r.iter('testcase'):
        for x in c.iter('failure'): print(' -',c.get('name'),(x.text or '')[:500])
P
exit "$status"
