# Samples of the loop thread by what a piece does.
import re,sys
from collections import Counter
t=open(sys.argv[1],encoding='utf-8',errors='replace').read(); tag=sys.argv[2]
leaf=Counter(); under=Counter(); n=0
for b in re.split(r'jdk\.(?:ExecutionSample|CPUTimeSample) \{',t)[1:]:
    f=[m[1] for m in re.finditer(r'^\s+([\w.$<>/]+)\(.*?\)\s*line:.*$',b,re.M)]
    if not any('sendAwayInPasses' in x for x in f): continue
    n+=1; leaf[f[0]]+=1
    for x in set(f): under[x]+=1
print('PROF',tag,'samples',n)
if n:
    for k,v in under.most_common(60): print(f'PROF {tag} under {100*v/n:5.1f} % {k}')
    for k,v in leaf.most_common(22): print(f'PROF {tag} leaf  {100*v/n:5.1f} % {k}')
