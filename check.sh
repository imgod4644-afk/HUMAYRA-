#!/data/data/com.termux/files/usr/bin/bash
cd "$HOME/HUMAYRA-" || exit 1
C=app/src/main/java/com/humayra/goddess/core
S=app/src/main/java/com/humayra/goddess/ui/HumayraSession.kt
ok=0; bad=0
chk() {
  f="$1"
  if [ ! -s "$f" ]; then echo "FAIL empty: $f"; bad=$((bad+1)); return; fi
  n=$(wc -l < "$f")
  if [ "$n" -lt 8 ]; then echo "FAIL short($n): $f"; bad=$((bad+1)); return; fi
  h=$(head -1 "$f")
  case "$h" in package*) ;; *) echo "FAIL header: $f"; bad=$((bad+1)); return;; esac
  t=$(tail -1 "$f")
  if [ "$t" != "}" ]; then echo "FAIL end: $f"; bad=$((bad+1)); return; fi
  o=$(grep -o "{" "$f" | wc -l)
  c=$(grep -o "}" "$f" | wc -l)
  if [ "$o" != "$c" ]; then echo "FAIL braces $o/$c: $f"; bad=$((bad+1)); return; fi
  if grep -q "~" "$f"; then echo "FAIL tilde: $f"; grep -n "~" "$f" | head -2; bad=$((bad+1)); return; fi
  echo "OK $f"; ok=$((ok+1))
}
need() {
  if grep -q "$1" "$2"; then echo "OK sym: $1"; else echo "FAIL sym: $1 in $2"; bad=$((bad+1)); fi
}
for f in "$C"/*.kt; do chk "$f"; done
need "fun openApp" "$C/DeviceTools.kt"
need "BengaliRomanizer.fold" "$C/DeviceTools.kt"
need "fun fold" "$C/BengaliRomanizer.kt"
need "applyLast" "$C/FastPath.kt"
need "fun image" "$C/MediaTools.kt"
need "fun run" "$C/ToolBus.kt"
need "FastPath.match" "$S"
need "logs = \"\")" "$S"
echo "----"
echo "ok=$ok bad=$bad"
if [ "$bad" = "0" ]; then echo "ALL GREEN"; else echo "NEEDS FIX"; fi
