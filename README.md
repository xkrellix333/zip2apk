# ZIP2APK

Android client for uploading a ZIP archive to this repository and starting a GitHub Actions APK build.

## Supported ZIP inputs
- Android Gradle projects containing `settings.gradle` or `settings.gradle.kts`.
- Web projects containing `index.html`. Files beside `index.html` are copied into the WebView assets folder, preserving relative paths.

## GitHub token permissions
Create a fine-grained personal access token limited to this repository with **Contents: Read and write** and **Actions: Read and write**. The app uploads `input.zip` and dispatches `.github/workflows/build.yml`. The token is encrypted on the device using Android Keystore and saved locally; it is not uploaded to this repository. Never share the token in chat.

## Build the Android client
Open this repository in Android Studio and build `:app:assembleDebug`, or run **Build ZIP2APK app** in GitHub Actions. The resulting artifact is named `ZIP2APK-android-app`.

## Build an uploaded project
In the app, enter owner `xkrellix333`, repository `zip2apk`, your token, and choose a ZIP. Tap **BUILD APK**. Open the repository's Actions tab and download `ZIP2APK-output` when the run succeeds.
