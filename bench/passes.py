"""Takes the passes of a server log apart: work on a core, ready without a core, stopped by the JVM, the rest."""
import re, sys
passes, stops, gcs = [], [], []
for line in open(sys.argv[1], encoding='utf8', errors='replace'):
    m = re.search(r'PASS (\d+) (\d+) (-?\d+) (-?\d+) \| read (\d+) (\d+) (\d+) \| (.*?) \| (.*?) \| (.*)', line)
    if m:
        passes.append((int(m[1]), *(int(m[i]) for i in (2, 3, 4)), m[8], m[9], m[10].strip(), f'faults from a file {m[5]}, disk {m[6]} ms, held back {m[7]} ms'))
        continue
    m = re.search(r'\[(\d{13})ms\]\[.*safepoint.*\] Safepoint "([^"]+)".*?(?:Total: )(\d+) ns', line)
    if m:
        end, name, total = int(m[1]), m[2], int(m[3])
        stops.append((end - total / 1e6, end, name, total / 1e6))
classes = []
if len(sys.argv) > 2:
    for line in open(sys.argv[2], encoding='utf8', errors='replace'):
        m = re.match(r'\[(\d{13})ms\]\s*(\S+) source: (\S+)', line)
        if m: classes.append((int(m[1]), m[2]))
crowd = [p for p in passes if p[4] != '-']
long = [p for p in passes if p[1] > 20_000]
def told(p):
    begin, end = p[0], p[0] + p[1] / 1000
    inside = [s for s in stops if s[0] < end and s[1] > begin]
    stopped = sum(min(end, s[1]) - max(begin, s[0]) for s in inside)
    rest = p[1] / 1000 - p[2] / 1000 - p[3] / 1000 - stopped
    loaded = [c[1].split('.')[-1] for c in classes if begin <= c[0] <= end + 1]
    return (f'[+{(p[0] - passes[0][0]) / 1000:.0f}s] {p[1] / 1000:.1f} ms: {p[7]}, classes loaded {len(loaded)} {",".join(loaded[:4])} | on a core {p[2] / 1000:.1f}, ready without a core {p[3] / 1000:.1f}, stopped by the JVM {stopped:.1f}'
            f' ({", ".join(s[2] for s in inside) or "-"}), rest {rest:.1f} | {p[4]} | {p[5]} | {p[6][:170]}')
print(f'safepoints {len(stops)}, the longest ms {max((s[3] for s in stops), default=0):.1f}')
print(f'hits at a crowd {len(crowd)}, passes over 20 ms {len(long)}, over 50 ms {sum(p[1] > 50_000 for p in long)}')
if crowd:
    later = sorted(p[1] / 1000 for p in crowd[1:])
    print('first hit at a crowd:', told(crowd[0]))
    if later:
        print(f'later ones: {len(later)}, median {later[len(later) // 2]:.1f} ms, longest {later[-1]:.1f} ms')
for p in sorted(long, key=lambda p: -p[1])[:16]:
    print('long', told(p))
