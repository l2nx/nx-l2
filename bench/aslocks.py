"""The passes that waited, in the words locks.py reads."""
import datetime, re, sys
for line in open(sys.argv[1], encoding='utf8', errors='replace'):
    m = re.search(r'PASS (\d+) (\d+) (-?\d+) (-?\d+) ', line)
    if not m: continue
    begin, took, core, ready = map(int, m.groups())
    if took < 20_000 or took - core - ready < 10_000: continue
    end = datetime.datetime.fromtimestamp((begin + took / 1000) / 1000, datetime.timezone.utc)
    print(f'SLOW pass 0 of {took} us, on the CPU {core} us, ready {ready} us, ends at {end.isoformat().replace("+00:00", "Z")}')
