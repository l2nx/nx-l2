#!/usr/bin/env bash
set -uf
case "$1" in
engine) bash bench/part.sh green 100 :engine:mail:test '*' ;;
server) bash bench/part.sh green 100 :chronicles:high-five:server:test '*ail*' ;;
boot) bash bench/part.sh green 60 :chronicles:high-five:boot:test '*rchitecture*' ;;
esac
