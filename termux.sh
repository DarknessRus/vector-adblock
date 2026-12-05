#!/data/data/com.termux/files/usr/bin/bash
# Creates your signing key and a public GitHub repo; GitHub Actions builds and releases the APK.
set -e
cd "$(dirname "$0")"
REPO="${1:-vector-adblock}"
KEYDIR="$HOME/vector-adblock-key"

pkg install -y git gh openjdk-17
gh auth status >/dev/null 2>&1 || gh auth login -h github.com -p https -w -s workflow
gh auth setup-git
LOGIN=$(gh api user -q .login)

# the same key must sign every version, otherwise Android refuses the update
mkdir -p "$KEYDIR"
if [ ! -f "$KEYDIR/key.p12" ]; then
  head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' > "$KEYDIR/password"
  keytool -genkeypair -keystore "$KEYDIR/key.p12" -storetype PKCS12 -alias adblock \
    -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=$LOGIN" \
    -storepass "$(cat "$KEYDIR/password")"
fi

[ -d .git ] || git init -q -b main
git config user.name "$LOGIN"
git config user.email "$LOGIN@users.noreply.github.com"
git add -A
git diff --cached --quiet || git commit -qm "Vector AdBlock"
gh repo create "$REPO" --public --source .
base64 -w0 "$KEYDIR/key.p12" | gh secret set KEYSTORE_B64 -R "$LOGIN/$REPO"
gh secret set KEYSTORE_PASS -R "$LOGIN/$REPO" < "$KEYDIR/password"
git push -u origin main

echo "Build: https://github.com/$LOGIN/$REPO/actions"
echo "APK:   https://github.com/$LOGIN/$REPO/releases/latest"
echo "Back up $KEYDIR (never share it)."
