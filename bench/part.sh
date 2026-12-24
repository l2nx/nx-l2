#!/usr/bin/env bash
# part.sh green <least number of tests> <gradle task> <filter>...      fails unless it compiles, as many tests are played and none fails
# part.sh red <name of a test that has to fail> <gradle task> <filter>...  fails unless that test is played and fails
set -uf
KIND=$1 WHAT=$2 TASK=$3; shift 3
F=(); for f in "$@"; do F+=(--tests "$f"); done
rm -rf $(echo "$TASK" | sed 's/^://; s/:[^:]*$//; s#:#/#g')/build/test-results
./gradlew "$TASK" "${F[@]}" --rerun > /tmp/t.log 2>&1; CODE=$?
grep -E " FAILED$|error:|^BUILD" /tmp/t.log | cut -c1-300 | sed "s/^ */FORM $KIND /"
grep -A6 -m3 -E "What went wrong|Could not|timed out" /tmp/t.log | cut -c1-240 | sed "s/^/FORM $KIND   /"
grep -A14 -m3 -E "Error:|Exception:" /tmp/t.log | grep -v "^ *at java\|^ *at org.junit" | cut -c1-240 | sed "s/^/FORM $KIND   /" | head -40
KIND=$KIND WHAT=$WHAT CODE=$CODE DIR=$(echo "$TASK" | sed 's/^://; s/:[^:]*$//; s#:#/#g')/build/test-results python3 - <<'P'
import glob, os, sys, xml.etree.ElementTree as E
kind, what, code = os.environ['KIND'], os.environ['WHAT'], int(os.environ['CODE'])
played, failed = [], []
for f in glob.glob(os.environ['DIR'] + '/**/*.xml', recursive=True):
    for c in E.parse(f).getroot().iter('testcase'):
        if c.find('skipped') is None:
            name = c.get('classname').split('.')[-1] + ' ' + c.get('name'); played.append(name)
            if c.find('failure') is not None or c.find('error') is not None: failed.append(name)
print(f'FORM {kind} VERDICT played {len(played)}, failed {len(failed)}, gradle {code}')
if kind == 'green': ok = code == 0 and not failed and len(played) >= int(what)
# The report calls a case of a test with parameters by its case alone, Gradle by both.
else: ok = bool(failed) and any(what in l and l.rstrip().endswith(' FAILED') for l in open('/tmp/t.log', encoding='utf8', errors='replace'))
print(f'FORM {kind} VERDICT ' + ('AS EXPECTED' if ok else 'NOT AS EXPECTED') + f' ({what})')
sys.exit(0 if ok else 1)
P
