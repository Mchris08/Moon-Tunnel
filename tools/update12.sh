#!/data/data/com.termux/files/usr/bin/bash
cd "$(dirname "$0")/.." || exit 1
M=app/src/main/AndroidManifest.xml
E=app/src/main/java/com/moontunnel/app/ExportDialog.kt

echo "== manifest"
if grep -q 'com.network.proxy' "$M"; then echo "already patched"; else
  sed -i '/<queries>/a\    <intent><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent>\n    <package android:name="com.network.proxy"/>\n    <package android:name="com.reqable.android"/>\n    <package android:name="tech.httptoolkit.android.v1"/>\n    <package android:name="com.guoshi.httpcanary.premium"/>' "$M"
fi
grep -c 'LAUNCHER' "$M"

echo "== export dialog"
sed -i 's/Block packet-capture apps/Anti-sniffing (block packet-capture apps)/' "$E"
sed -i '/Block when another VPN is active/d' "$E"
sed -i 's/ || vpn || / || /' "$E"
sed -i 's/put("blockVpn", vpn)/put("blockVpn", true)/' "$E"
grep -n 'Anti-sniffing\|blockVpn\|another VPN' "$E"

echo "== logos"
D=app/src/main/res/drawable
mkdir -p "$D"
for n in telegram whatsapp youtube facebook tiktok instagram x discord; do
  ok=0
  for v in latest 13.21.0 11.14.0; do
    p=$(curl -fsSL "https://cdn.jsdelivr.net/npm/simple-icons@$v/icons/$n.svg" | sed -n 's/.*<path d="\([^"]*\)".*/\1/p')
    if [ ${#p} -gt 40 ]; then
      printf '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:fillColor="#FFFFFFFF" android:pathData="%s"/></vector>\n' "$p" > "$D/ic_brand_$n.xml"
      echo "logo ok: $n"; ok=1; break
    fi
  done
  [ "$ok" = 0 ] && echo "logo FAILED (placeholder kept): $n"
done
