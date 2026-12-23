# For each long pass: what the log of the JVM says about its time.
import re,sys
passes=open(sys.argv[1],encoding='utf-8',errors='replace').read().split('\n'); log=open(sys.argv[2],encoding='utf-8',errors='replace').read().split('\n')
ev=[]
for l in log:
    m=re.match(r'\[(\d+)ms\]\s*(?:\[[^\]]*\]\s*)*(.*)',l)
    if m: ev.append((int(m[1]),m[2]))
n=0
for l in passes:
    m=re.match(r'PASS before (\w+) from (\d+) stay (\d+) summons (\w+):.*?longest:(.*)',l)
    if not m: continue
    n+=1
    for at,took,up in re.findall(r'(\d+)=(\d+)@(\d+)',m[5]):
        if int(at)>0 and int(took)>11000 and (n-1)%6:
            a,b=int(up)-3,int(up)+int(took)//1000+3
            near=[f'{t}:{x[:110]}' for t,x in ev if a<=t<=b]
            print('OUTLIER',m[1],'summons',m[4],'round',(n-1)%6,'pass',at,'us',took,'at',up,'|',' ; '.join(near[:14]) or 'nothing in the log')
