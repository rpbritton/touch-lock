# Releasing

## One-time signing setup

Generate a PKCS12 keystore (use the same password for store and key when
prompted):

```bash
keytool -genkeypair -v \
  -keystore ~/touch-lock-release.jks \
  -alias touch-lock \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storetype PKCS12
```

Back up `touch-lock-release.jks` and its passwords somewhere safe. Android
requires the same signing key for updates; losing it means installed copies
cannot be updated in place (a new key requires uninstalling, losing local
state).

Add the repository secrets (names are shared with `map-app`):

```bash
base64 -w0 ~/touch-lock-release.jks > /tmp/touch-lock-release.b64
gh secret set ANDROID_KEYSTORE_BASE64 < /tmp/touch-lock-release.b64
gh secret set ANDROID_KEYSTORE_PASSWORD
gh secret set ANDROID_KEY_ALIAS --body touch-lock
gh secret set ANDROID_KEY_PASSWORD
rm /tmp/touch-lock-release.b64
```

On macOS use `base64 -i ~/touch-lock-release.jks -o /tmp/touch-lock-release.b64`.
Never commit the keystore or `keystore.properties`; both are gitignored.

## Cut a release

Push a `v*` tag (it must exist on the remote for manual `workflow_dispatch`
runs too):

```bash
git tag v1.0.0
git push origin v1.0.0
```

The workflow builds and tests, signs the APK, verifies it with `apksigner
--print-certs`, and uploads `touch-lock-<tag>.apk` plus its `.sha256` to a
GitHub Release. Version name is the tag without `v`; `versionCode` is `1000 +`
the number of commits reachable from the tagged commit. Keep tags moving
forward so `versionCode` never decreases. Prefer immutable tags: re-running the
workflow for the same tag replaces the APK and checksum, not the release notes.

Record the signing certificate SHA-256 printed by the verification step (or
`keytool -list -v -keystore ~/touch-lock-release.jks -alias touch-lock`) so
future releases can be checked against it.

Uninstall any debug-signed install before installing the first release-signed
APK; Android refuses to update across different signatures.
