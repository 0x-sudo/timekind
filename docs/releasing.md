# Release Timekind

The [release workflow](../.github/workflows/release.yml) runs on `v*` tags. It runs the checks, signs `timekind.apk`, and publishes it to GitHub Releases.

## One-time setup

Add these GitHub Actions repository secrets:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Release keystore encoded as Base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Release key alias |
| `ANDROID_KEY_PASSWORD` | Release key password |

Back up the keystore. Keep the same signing key for updates. An APK signed with a different key cannot replace the local debug-signed install.

## Make a release

1. Update `versionCode` and `versionName` in [`app/build.gradle.kts`](../app/build.gradle.kts).
2. Commit and push the change, then push its version tag (for example, `v1.0.1`).
3. Check the workflow run. GitHub publishes the release after the signed APK is verified and uploaded.
To retry an existing tag after a workflow fix, open **Actions → Publish APK release → Run workflow**. Select `main` and enter the existing tag.
