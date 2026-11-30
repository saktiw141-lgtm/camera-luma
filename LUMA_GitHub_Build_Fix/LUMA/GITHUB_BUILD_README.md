# LUMA GitHub Actions build

This workflow builds the Android project on GitHub Actions without requiring Android Studio on your local laptop.

## Important repository layout

Keep the Android project files in the repository. Either commit the project root files (`settings.gradle.kts`, `build.gradle.kts`, `app/`) at repository root, or keep the project inside the `LUMA/` folder. The workflow detects either layout.

## How to use
1. Upload/commit the complete project files to GitHub. Do not upload only `.github/workflows`.
2. In the repository, open **Actions**.
3. Choose **LUMA Android Build**.
4. Select **Run workflow** if using `workflow_dispatch`.
5. After the run succeeds, open the run and download the `LUMA-debug-apk` artifact.

The workflow installs Java 17 and Gradle 8.9, then runs `assembleDebug`.
