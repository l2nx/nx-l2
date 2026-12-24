"""locks.py <t.log> <locks.log> <clock> <maps>: what bpftrace saw in the time of each slow pass. clock: 'realtime monotonic' in ns, taken together."""
import re, sys, datetime as d, collections as c
def at(z): return d.datetime.fromisoformat(z.replace('Z', '+00:00')).timestamp()
real, mono = map(int, open(sys.argv[3]).read().split()); base = None; code = []
for l in open(sys.argv[4], errors='replace'):
    lo = int(l.split('-')[0], 16)
    if 'libjvm.so' in l and base is None: base = lo; print('LOCKS libjvm at %x' % base)
ev = []; cur = None
for l in open(sys.argv[2], errors='replace'):
    m = re.match(r'(\d+) (HELD|MMAP|FUTEX|WAIT) (.*)', l)
    if m: cur = [(int(m[1]) - mono + real) / 1e9, m[2], m[3].strip(), []]; ev.append(cur)
    elif cur and l.strip(): cur[3].append(l.strip())
def frame(f):
    m = re.match(r'(0x)?([0-9a-f]{9,})$', f.split()[0])
    return 'jvm+%x' % (int(m[2], 16) - base) if m and base and 0 <= int(m[2], 16) - base < 0x3000000 else f[:70]
def show(e): return f'{e[1]} {e[2]} [' + ' < '.join(frame(f) for f in e[3][:24]) + ']'
print('LOCKS all', c.Counter(e[1] for e in ev)); by = c.Counter()
for e in ev:
    if e[1] == 'HELD': m = re.search(r'write (\d) by (.+?) pid', e[2]); by[(m[2], 'write' if m[1] == '1' else 'read', ' < '.join(re.sub(r'\+\d+$', '', f) for f in e[3][:7]))] += 1
for k, n in by.most_common(14): print('LOCKS holder', n, k)
for l in open(sys.argv[1], errors='replace'):
    m = re.search(r'SLOW (pass \d+) of (\d+) us, on the CPU (\d+).* ends at (\S+Z)', l)
    if not m: continue
    e = at(m[4]); s = e - int(m[2]) / 1e6; print(f'LOCKS SLOW {m[1]} of {int(m[2]) / 1000:.1f} ms, on the CPU {int(m[3]) / 1000:.1f}')
    for x in ev:
        if s <= x[0] <= e + 0.2 and x[0] - s < 0.6 and 'Unsafe_Park' not in ' '.join(x[3]): print(f'LOCKS   +{1000 * (x[0] - s):.0f} {show(x)}'[:2400])
