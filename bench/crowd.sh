#!/usr/bin/env bash
set -uf
case "$1" in
arch) bash bench/part.sh green 60 :chronicles:high-five:boot:test '*architecture*' ;;
server) bash bench/part.sh green 3000 :chronicles:high-five:server:test '*' ;;
scripts) bash bench/part.sh green 500 :chronicles:high-five:scripts:test '*' ;;
esac
