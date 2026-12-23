#!/usr/bin/env bash
# Temporary: what holds the first hit at a crowd up with the collector of the server.
J="-XX:+UseZGC -Xms3g -XX:+AlwaysPreTouch -Xlog:safepoint*=info,gc*=info:file=/tmp/vm.log:utctime,uptime:filecount=0 -XX:StartFlightRecording:filename=/tmp/z.jfr,settings=profile,maxsize=800m,jdk.ZPageAllocation#enabled=true,jdk.ZPageAllocation#threshold=1ms,jdk.ZAllocationStall#enabled=true,jdk.ClassLoad#enabled=true,jdk.ClassLoad#threshold=1ms,jdk.JavaMonitorEnter#threshold=1ms,jdk.ThreadPark#threshold=1ms,jdk.FileRead#threshold=1ms,jdk.FileWrite#threshold=1ms,jdk.SafepointBegin#enabled=true,jdk.SafepointEnd#enabled=true,jdk.ExecuteVMOperation#enabled=true,jdk.ExecuteVMOperation#threshold=1ms,jdk.Deoptimization#enabled=true,jdk.Compilation#threshold=20ms"
./gradlew :chronicles:high-five:boot:measureFights --tests '*FightSpeed.crowd*' "-Pfight.jvm=$J" > c.log 2>&1
grep -aE 'CROWD (skill 4106|SLOW)|BUILD|FAILED$|error:|OutOfMemory' c.log | cut -c1-330 | sed "s/^ */RESULT /"
grep -a 'What went wrong' -A8 c.log | cut -c1-250 | sed "s/^/RESULT /"
jfr print --json --stack-depth 12 --events jdk.ZPageAllocation,jdk.ZAllocationStall,jdk.GCPhasePause,jdk.ClassLoad,jdk.JavaMonitorEnter,jdk.ThreadPark,jdk.FileRead,jdk.FileWrite,jdk.SafepointBegin,jdk.ExecuteVMOperation,jdk.Deoptimization,jdk.Compilation,jdk.ExecutionSample /tmp/z.jfr > /tmp/z.json
python3 - <<'P'
import json,re,datetime as D
def ts(x): x=re.sub(r'(\.\d{6})\d*',r'\1',x).replace('Z','+00:00'); return D.datetime.fromisoformat(x).timestamp()
ev=json.load(open('/tmp/z.json'))['recording']['events']
E=[]
for e in ev:
    v=e['values']; t=ts(v['startTime']); m=re.match(r'PT([\d.]+)S',v.get('duration') or ''); d=float(m[1])*1000 if m else 0
    th=(v.get('eventThread') or v.get('sampledThread') or {}); E.append((t,d,e['type'],th.get('javaName') or th.get('osName') or '',v))
E.sort(key=lambda x:x[0])
for l in open('c.log',errors='replace'):
    m=re.search(r'SLOW ([\d.]+) ms.*ended (\S+)',l)
    if not m or float(m[1])<30: continue
    b=ts(m[2]); a=b-float(m[1])/1000; print('RESULT ==',l.strip()[:200])
    n=0
    for t,d,ty,th,v in E:
        if t+d/1000<a or t>b: continue
        if ty=='jdk.ExecutionSample' and th!='l2nx-loop-world': continue
        st=(v.get('stackTrace') or {}).get('frames') or []; f=' < '.join(x['method']['type']['name'].split('/')[-1]+'.'+x['method']['name'] for x in st[:5])
        x={k:str(w)[:60] for k,w in v.items() if k in('operation','name','type','reason','path','size','loadedClass','monitorClass','parkedClass','compiler','method')}
        print('RESULT   +%.1f ms %s %.1f ms [%s] %s %s'%((t-a)*1000,ty,d,th,x,f)); n+=1
        if n>60: break
P
grep -aE 'Safepoint' /tmp/vm.log | awk -F'Total: ' '{split($2,a," "); if (a[1]>5000000) print "RESULT vm " $0}' | cut -c1-260 | head -40
