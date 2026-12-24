#!/usr/bin/env bash
set -uf
C=chronicles/high-five/server/src/main/java/app/l2nx/highfive/skill/Casts.java
S=:chronicles:high-five:server:test
case "$1" in
green) bash bench/part.sh green 40 $S '*CastsTest*' ;;
red) git show 6ec917d829:$C > $C; bash bench/part.sh red finish_shouldBeginOnlyTheNewer $S '*CastsTest*' ;;
esac
