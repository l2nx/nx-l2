# Each long pass of a fresh JVM: wall time, CPU time of its thread, and what the JVM logged meanwhile.
import re,sys
from collections import Counter
P=open(sys.argv[1],encoding='utf-8',errors='replace').read().split('\n'); L=open(sys.argv[2],encoding='utf-8',errors='replace').read().split('\n'); tag=sys.argv[3]
ev=[]
for l in L:
    m=re.match(r'\[(\d+)ms\]\[[^\]]*\]\[([^\]]*)\]\s*(.*)',l)
    if m: ev.append((int(m[1]),m[2].strip(),m[3]))
n=0
for l in P:
    m=re.match(r'PASS before (\w+) from (\d+) stay (\d+) summons (\w+): (\d+) passes, (\d+) ms busy of (\d+) ms, over 10 ms (\d+), longest:(.*)',l)
    if not m: continue
    for at,took,cpu,up in re.findall(r'(\d+)=(\d+)c(\d+)@(\d+)',m[9]):
        if int(took)<11000: continue
        a,b=int(up)-1,int(up)+int(took)//1000+1
        near=[e for e in ev if a<=e[0]<=b]; c=Counter(t.replace(' ','') for _,t,_ in near)
        say=[f'{t} {x[:90]}' for _,t,x in near if ('gc' in t and re.search('Pause|Stall|Garbage|Relocat',x)) or 'safepoint' in t][:5]
        print('WHY',tag,'round',n,'pass',at,'of',m[5],'wall us',took,'cpu us',cpu,dict(c),say)
    n+=1
