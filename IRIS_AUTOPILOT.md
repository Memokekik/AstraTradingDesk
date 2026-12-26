# IRIS Autopilot

## What runs automatically

The GitHub Actions workflow `.github/workflows/iris-autopilot.yml` performs a nightly validation of the `build/iris-compose-apk` development branch (06:00 Türkiye time) and can also be started manually.

Each run:
1. Checks out the current development branch.
2. Sets up Java, Android SDK, NDK, CMake and Gradle.
3. Runs `testDebugUnitTest`.
4. Builds a debug APK with `assembleDebug`.
5. Stores the APK as a seven-day GitHub Actions artifact.
6. If validation fails, opens one tracking issue or comments on the existing open failure issue.

## Important limitation

This is an unattended **validation/build loop**, not an AI coding agent. GitHub Actions cannot make ChatGPT continue working outside this conversation. This workflow does not invent code changes, merge branches, touch signing secrets, or submit exchange orders.

A true code-writing agent would need a separately configured and authorized coding model, a narrowly scoped GitHub token or GitHub App, task-by-task review, and strict limits on what it may change. Provider credentials must be stored as GitHub Actions secrets and never committed to the repository.

## Safety rules

- Development work stays on `build/iris-compose-apk`.
- No automatic merge to `main`.
- No real-money exchange trading or private order API.
- Failing checks create a visible issue rather than an endless retry loop.
- A green CI run does not replace installation and real-device testing.
