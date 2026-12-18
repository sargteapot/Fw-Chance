#!/usr/bin/env bash
# Explicit owner-only publication after permanent signing backup and device acceptance.
set -euo pipefail
umask 077
repo=sargteapot/Fw-Chance
dir="${HOME}/.fw-signing/chance"
test -s "$dir/fingerprint"
test -s "$dir/chance.p12"
test -s "$dir/password"
expected="$(cat "$dir/fingerprint")"
test "$(gh variable get FW_CHANCE_SIGNER_SHA256 -R "$repo")" = "$expected"
printf 'Type CONFIRMED after backing up the permanent keystore/password separately and testing the signed build: '
read -r answer
test "$answer" = CONFIRMED
run="${1:?Supply the successful signed candidate workflow run ID}"
test "$(gh run view "$run" -R "$repo" --json conclusion --jq .conclusion)" = success
test "$(gh run view "$run" -R "$repo" --json workflowName --jq .workflowName)" = "Android build"
event="$(gh run view "$run" -R "$repo" --json event --jq .event)"
case "$event" in
  workflow_dispatch) ;;
  push)
    sha="$(gh run view "$run" -R "$repo" --json headSha --jq .headSha)"
    gh api "repos/$repo/commits/$sha" --jq .commit.message | grep -F '[signed candidate]' >/dev/null ;;
  *) echo "Not an explicit signed candidate"; exit 1 ;;
esac
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
gh run download "$run" -R "$repo" -n FW-Chance-signed-candidate -D "$tmp"
test -s "$tmp/FW-Chance-12.apk"
commit="$(gh run view "$run" -R "$repo" --json headSha --jq .headSha)"
gh release create v0.1.11-alpha "$tmp/FW-Chance-12.apk" -R "$repo" --target "$commit" --prerelease --title "FW Chance 0.1.11-alpha" --notes "Fixed/random overall run duration, focused alarm controls, finite wheel stop, and random tools as timer results."
# The marker is enabled only after the public release exists. Hub independently verifies APK details.
gh api "repos/$repo/contents/fw-app.json" > "$tmp/marker-response.json"
python3 - "$tmp/marker-response.json" "$expected" > "$tmp/marker-update.json" <<'PY'
import sys,json,base64
response=json.load(open(sys.argv[1])); marker=json.loads(base64.b64decode(response['content']))
marker['publish']=True
marker['certificateSha256']=sys.argv[2]
print(json.dumps({'message':'Enable verified FW Chance catalogue discovery','sha':response['sha'],'content':base64.b64encode((json.dumps(marker,indent=2)+'\n').encode()).decode()}))
PY
gh api --method PUT "repos/$repo/contents/fw-app.json" --input "$tmp/marker-update.json" >/dev/null
gh workflow run publish-catalogue.yml -R sargteapot/Fw-hubapp --ref main
echo "Release published and signed Hub catalogue refresh requested. Verify publisher completion."
