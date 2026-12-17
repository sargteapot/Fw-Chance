#!/usr/bin/env bash
# Run on the owner's trusted device. Secrets remain local or in GitHub Actions.
set -euo pipefail
umask 077
REPO=sargteapot/Fw-Chance
DIR="${HOME}/.fw-signing/chance"
mkdir -p "$DIR"
chmod 700 "$DIR"
command -v gh >/dev/null
command -v keytool >/dev/null
command -v openssl >/dev/null
gh auth status >/dev/null
# Do not create a replacement key on a new device if this identity is already pinned.
remote_pin="$(gh variable list -R "$REPO" --json name,value --jq '.[] | select(.name=="FW_CHANCE_SIGNER_SHA256") | .value')"
if [[ -n "$remote_pin" && (! -s "$DIR/chance.p12" || ! -s "$DIR/password") ]]; then
    echo "A permanent signer is already pinned. Restore the original key/password instead of generating a replacement."
    exit 1
fi
if [[ ! -e "$DIR/chance.p12" && ! -e "$DIR/password" ]]; then
    openssl rand -hex 32 > "$DIR/password"
    keytool -genkeypair -keystore "$DIR/chance.p12" -storetype PKCS12 -alias chance -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=FW Chance, O=Ford Walls, C=NZ" -storepass:file "$DIR/password" -keypass:file "$DIR/password"
fi
test -s "$DIR/chance.p12" && test -s "$DIR/password" || { echo "Incomplete existing signing setup; restore the original pair, do not regenerate."; exit 1; }
keytool -exportcert -keystore "$DIR/chance.p12" -storetype PKCS12 -alias chance -storepass:file "$DIR/password" | openssl dgst -sha256 | awk '{print $NF}' > "$DIR/fingerprint"
if [[ -n "$remote_pin" && "$(cat "$DIR/fingerprint")" != "$remote_pin" ]]; then
    echo "Local certificate does not match the permanent signer. Refusing to overwrite secrets."
    exit 1
fi
base64 < "$DIR/chance.p12" | tr -d '\n' | gh secret set FW_CHANCE_KEYSTORE_B64 -R "$REPO"
gh secret set FW_CHANCE_STORE_PASSWORD -R "$REPO" < "$DIR/password"
gh variable set FW_CHANCE_SIGNER_SHA256 -R "$REPO" --body "$(cat "$DIR/fingerprint")"
printf '\nPermanent key and password saved privately in %s.\n' "$DIR"
printf 'Back up the password-protected chance.p12 and its password separately before distributing any APK.\n'
printf 'Signer SHA-256: %s\n' "$(cat "$DIR/fingerprint")"
