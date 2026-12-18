# Abutorab M.L. High School Routine

Official Android class routine viewer for Abutorab M.L. High School (Mirsarai, Chattogram).

- Browse schedules **By Teacher**, **By Class**, or **By Period** with zoomable weekly grids and teacher statistics.
- Supports **English** and **Bengali** display modes and light/dark themes.
- Automatically syncs and caches the routine in the background for offline viewing.

## Release rules

- Never delete or recreate the workflow file (`.github/workflows/android-release.yml`).
- Never change the keystore secret (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
- `versionCode` comes from `BUILD_NUMBER` (`1000 + BUILD_NUMBER`, defaulting to `1` for local builds without `BUILD_NUMBER`).

## Updating the routine data

- In Apps Script, use **Deploy > Manage deployments > pencil icon > Version: New version > Deploy**.
- Never use **New deployment**, because it creates a new URL and every installed app stops updating.

## Publishing an update to teachers

1. On the GitHub website, open **Releases**.
2. Open the chosen release and select **Edit**.
3. Write the release notes (English and Bengali) after the `notes:` line.
4. Untick **Set as a pre-release**.
5. Tick **Set as the latest release**.
6. Select **Update release**.
