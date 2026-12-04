#!/usr/bin/env bash
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

emulator_dir=$(mktemp -d)
trap 'rm -rf "$emulator_dir"' EXIT
cp firestore.rules "$emulator_dir/firestore.rules"
cat > "$emulator_dir/firebase.json" <<'JSON'
{
  "firestore": { "rules": "firestore.rules" },
  "emulators": {
    "firestore": { "host": "127.0.0.1", "port": 8185 },
    "ui": { "enabled": false }
  }
}
JSON
GCP_PROJECT=demo-pairing-tests firebase emulators:exec \
  --config "$emulator_dir/firebase.json" --project demo-pairing-tests --only firestore \
  'node --test --test-concurrency=1 firestore.test.js functions/pairing.test.js'
