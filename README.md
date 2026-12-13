<div align="center">
<img width="1200" height="475" alt="GHBanner" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# Run and deploy your AI Studio app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/83071d92-32ac-4996-9102-a435ee723c83

## Run Locally

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)


1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Create a file named `.env` in the project directory and set `GEMINI_API_KEY` in that file to your Gemini API key (see `.env.example` for an example)
5. Remove this line from the app's `build.gradle.kts` file: `signingConfig = signingConfigs.getByName("debugConfig")`
6. Run the app on an emulator or physical device

## Release rules

- Never delete or recreate the workflow file (`.github/workflows/android-release.yml`).
- Never change the keystore secret (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
- `versionCode` comes from `BUILD_NUMBER` (`1000 + BUILD_NUMBER`, defaulting to `1` for local builds without `BUILD_NUMBER`).

## Updating the routine data

- In Apps Script, use **Deploy > Manage deployments > pencil icon > Version: New version > Deploy**.
- Never use **New deployment**, because it creates a new URL and every installed app stops updating.

