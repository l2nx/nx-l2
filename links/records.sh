#!/bin/bash
# after the tests of boot: every record of a scene that came out another way, packed into the log
cd "$(dirname "$0")/.."; R=chronicles/high-five/boot/src/test/resources; O=$PWD/changed; rm -rf $O; mkdir -p $O
for D in /tmp chronicles/high-five/boot/build/tmp/test; do [ -d $D ] || continue
  (cd $R && find . -type f) | while read -r f; do [ -f "$D/$f" ] && ! cmp -s "$D/$f" "$R/$f" && { mkdir -p "$O/$(dirname "$f")"; cp "$D/$f" "$O/$f"; echo "CHANGED $f $(diff "$R/$f" "$D/$f" | grep -c '^>')"; }; done
done
tar czf - -C $O . | base64 -w 160 | sed 's/^/PACK /'
