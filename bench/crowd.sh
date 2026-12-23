#!/usr/bin/env bash
# Temporary: the tests of the review without their fixes, then the hit at a crowd.
C=chronicles/high-five/server/src/main/java/app/l2nx/highfive/skill/CrowdHit.java
T=":chronicles:high-five:boot:test --tests *HighFiveApplicationTest*CrowdHits*"
echo "== the crowd"
./gradlew :chronicles:high-five:boot:measureFights --tests '*FightSpeed.crowd*' > c.log 2>&1
grep -aE 'CROWD|BUILD|FAILED$|error:|OutOfMemory|Problem with a batch' c.log | cut -c1-420 | sed 's/^/RESULT /'
grep -a 'What went wrong' -A8 c.log | cut -c1-250 | sed 's/^/RESULT /'
