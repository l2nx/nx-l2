#!/usr/bin/env bash
set -uf
case "$1" in
arch) bash bench/part.sh green 200 :chronicles:high-five:boot:test '*architecture*' ;;
engine) bash bench/part.sh green 300 :engine:core:test '*' ;;
server) bash bench/part.sh green 3000 :chronicles:high-five:server:test '*' ;;
esac
