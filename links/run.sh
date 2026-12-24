#!/bin/bash
set -e
P="$(echo chronicles/high-five/boot/build/install/game-server/lib)/*"
mkdir -p /tmp/links && javac -cp "$P" -d /tmp/links links/Links.java
for i in 1 2 3 4 5; do for m in old samelib same; do java -cp "/tmp/links:$P" Links $m 2>/dev/null; done; done
java -cp "/tmp/links:$P" Links roots 2>/dev/null
