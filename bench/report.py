import json, re, statistics as st, sys
rounds = range(2, int(sys.argv[1]) + 1)
def read(v, n):
    return {m[1]: (int(m[2]), int(m[3])) for m in re.finditer(r'SPEED ([^|]+)\|(\d+) ns\|(\d+) B', open(f'/tmp/r/{v}-{n}.log').read())}
b = {n: read('before', n) for n in rounds}; a = {n: read('after', n) for n in rounds}
off = lambda key: 'no cast' if key.startswith('cast') else 'no blow'
t = 2.57 if len(rounds) < 8 else 2.2 if len(rounds) < 20 else 2.05
of_all = {'every blow': [], 'every cast': []}
for key in b[2]:
    net = lambda r, n: r[n][key][0] - (0 if key.startswith('no ') else r[n][off(key)][0])
    d = [100 * (net(a, n) / net(b, n) - 1) for n in rounds]
    half = t * st.stdev(d) / len(d) ** .5
    if not key.startswith('no '):
        of_all['every cast' if key.startswith('cast') else 'every blow'].append(d)
    print('RAW', json.dumps([key, d, [net(b, n) for n in rounds], [net(a, n) for n in rounds], [b[n][key][1] for n in rounds], [a[n][key][1] for n in rounds]]))
    print(f"RESULT {key:22} net {st.mean(net(b, n) for n in rounds):6.0f} -> {st.mean(net(a, n) for n in rounds):6.0f} ns {st.mean(d):+6.1f} % +- {half:4.1f} | median {st.median(d):+5.1f} | bytes {st.median(b[n][key][1] for n in rounds):.0f} -> {st.median(a[n][key][1] for n in rounds):.0f} | {[round(x) for x in d]}")
for name, rows in of_all.items():
    d = [st.mean(column) for column in zip(*rows)]
    print(f"RESULT {name:22} {st.mean(d):+6.1f} % +- {t * st.stdev(d) / len(d) ** .5:4.1f} | median {st.median(d):+5.1f}")
