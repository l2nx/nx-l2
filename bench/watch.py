"""watch.py <out>: as root, outside of the JVM. Every millisecond the state of the thread l2nx-loop-world; when it has not run for 6 ms, the kernel stacks of it and of the others.
A gap of its own says that the machine stood still."""
import os, sys, time
out = open(sys.argv[1], 'w', buffering=1)
def rd(p):
    try:
        with open(p) as f: return f.read()
    except OSError as e: return '?' + type(e).__name__
def find():
    for pid in filter(str.isdigit, os.listdir('/proc')):
        if rd(f'/proc/{pid}/comm').strip() != 'java': continue
        try: tids = os.listdir(f'/proc/{pid}/task')
        except OSError: continue
        for tid in tids:
            if rd(f'/proc/{pid}/task/{tid}/comm').strip() == 'l2nx-loop-world': return pid, tid
def state(t):
    s = rd(t + '/stat'); return s[s.rfind(')') + 2: s.rfind(')') + 3]
def stack(t): return ' < '.join(l.split(' ', 1)[-1].split('+')[0] for l in rd(t + '/stack').splitlines()[:12])
def dump(pid, tid):
    r = [f'LOOP {state(f"/proc/{pid}/task/{tid}")} syscall {rd(f"/proc/{pid}/task/{tid}/syscall").split(" ")[0].strip()} [{stack(f"/proc/{pid}/task/{tid}")}]']; idle = 0
    for o in os.listdir(f'/proc/{pid}/task'):
        if o == tid: continue
        t = f'/proc/{pid}/task/{o}'; s = state(t); k = stack(t)
        if s == 'S' and ('futex' in k or 'epoll' in k or 'poll' in k or 'nanosleep' in k): idle += 1; continue
        r.append(f'{rd(t + "/comm").strip()} {s} [{k}]')
    return r, idle
while True:
    found = find()
    if not found: time.sleep(0.5); continue
    pid, tid = found; t = f'/proc/{pid}/task/{tid}'; out.write(f'{time.time():.4f} watching {pid} {tid}\n'); since = None; dumped = None; last = time.time(); looks = 0
    while True:
        time.sleep(0.001); now = time.time()
        if now - last > 0.010: out.write(f'{now:.4f} THE WATCHER stood for {1000 * (now - last):.1f} ms\n')
        last = now; s = state(t); looks += 1
        if not s or s == '?' or not os.path.exists(t): out.write(f'{now:.4f} gone after {looks} looks\n'); break
        if s == 'R':
            if since and dumped and now - since < 0.5: out.write(f'{now:.4f} SLEPT {1000 * (now - since):.1f} ms, idle threads {dumped[1]}: ' + ' ;; '.join(dumped[0])[:3500] + '\n')
            since = dumped = None
        else:
            if since is None: since = now
            if dumped is None and now - since > 0.006: dumped = dump(pid, tid); last = time.time()
