python3 - <<'P'
p='tools/load/app/build.gradle.kts'; s=open(p).read()
a='    mustRunAfter(tasks.test)\n}\n\ntasks.check'
assert a in s
open(p,'w').write(s.replace(a,'    mustRunAfter(tasks.test)\n    testLogging.showStandardStreams = true\n    systemProperty("log4j2.level", "INFO")\n}\n\ntasks.check'))
P
./gradlew :tools:load:app:serverTest --tests '*SilentDatabaseTest' > /tmp/s.log 2>&1; echo "FORM exit $?"
grep -E "Silent for|Caught up|entry took|error:|AssertionError|^ +PT?[0-9]|^ +[0-9.]+[SM]|ConditionTimeout|went wrong|FAILED" /tmp/s.log | cut -c1-330 | head -80 | sed 's/^/FORM /'
G=$(find tools/load/app/build/silent-database -name 'game-game.log' | head -1)
grep -cE "Connection is not available" "$G" | sed 's/^/FORM connection timeouts /'
grep -E "over the .* ms budget" "$G" | sed -E 's/^(\S+) .*pass ([0-9]+) took ([0-9.]+) ms.*slowest task ([0-9.]+) ms: (\S+)/\3 ms pass \2 at \1 | \4 \5/' | sort -n -r | head -6 | cut -c1-200 | sed 's/^/FORM long /'
grep -E " (WARN|ERROR) " "$G" | sed -E 's/^\S+ +(\w+) .*\] (\S+) +: (.*)$/\1 \2 \3/; s/[0-9a-f]{8}-[0-9a-f-]{27}/ID/g; s/[0-9]+/N/g' | cut -c1-170 | sort | uniq -c | sort -rn | head -25 | sed 's/^/FORM log /'
