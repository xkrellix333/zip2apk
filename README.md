# ZIP2APK

Android client for uploading a ZIP archive to this repository and starting a GitHub Actions APK build.

## Supported ZIP inputs
- Android Gradle projects containing `settings.gradle` or `settings.gradle.kts`.
- Web projects containing `index.html`. Files beside `index.html` are copied into the WebView assets folder, preserving relative paths.

## GitHub token permissions
Create a fine-grained personal access token limited to this repository with **Contents: Read and write** and **Actions: Read and write**. The app uploads `input.zip` and dispatches `.github/workflows/build.yml`. The token is encrypted on the device using Android Keystore and saved locally; it is not uploaded to this repository. Never share the token in chat.

## Persistent app signing (required for in-place updates)
The Android package ID stays `com.xkrellix.zip2apk`. Release APKs must always use the same private signing key so Android can update the installed app without uninstalling it or clearing its app data.

In GitHub repository **Settings → Secrets and variables → Actions**, add these repository secrets:
- `ZIP2APK_KEYSTORE_BASE64`
- `ZIP2APK_KEYSTORE_PASSWORD`
- `ZIP2APK_KEY_ALIAS`
- `ZIP2APK_KEY_PASSWORD`

Keep the keystore and passwords private and backed up. Never commit them to this repository. The `Build ZIP2APK app` workflow builds a signed release APK and automatically increases `versionCode` for each run.

The old 1.1 APK was signed with a temporary CI debug key. It cannot be updated by the new permanent release key. **One uninstall is required when moving from 1.1 to the first permanently signed release.** After installing that release, future versions can be installed over it and the locally stored token/settings remain.

## Build the Android client
After adding the four signing secrets, open **Actions → Build ZIP2APK app → Run workflow**. Download the `ZIP2APK-android-app-v1.2` artifact.

## Build an uploaded project
In the app, enter owner `xkrellix333`, repository `zip2apk`, your token, and choose a ZIP. Tap **СОБРАТЬ APK**. The app waits for the GitHub Actions build, downloads the artifact, extracts the APK and saves it under `Download/ZIP2APK`.
