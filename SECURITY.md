# Security

## Signing key management

- The release keystore must **never** be committed to this repository, attached to
  issues/releases, or shared in chat/logs.
- Local builds read signing credentials from environment variables only
  (e.g. `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- CI release builds read the keystore from GitHub Secrets:
  `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
  If those secrets are absent, CI falls back to a debug/temporary signature and
  the Release notes must say so.
- If a keystore password has ever been shared outside a secret store, rotate it
  (re-sign with a new key/password) before publishing releases signed with it.
  Note: changing the signing key means existing installs cannot upgrade in place.
- Keep an offline backup of the keystore; losing it means losing the ability to
  ship upgrades under the same signature.

## Scope

This module does not modify the Antigravity APK, does not bypass its signature
checks, and does not collect or upload user data.
