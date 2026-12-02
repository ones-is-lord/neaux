# Android Studio and Build Notes

## Open the project

1. `File > Open` and select the repository root (the folder containing `settings.gradle.kts`).
2. Use **JDK 17**.
3. Install Android SDK Platform 36 and build-tools matching `app/build.gradle.kts`.
4. Let Gradle sync. The root project is `neaux`; the only module is `:app`.

## Gradle commands

```bash
./gradlew :app:assembleGithubDebug
./gradlew :app:assembleGithubRelease
./gradlew :app:lint
./gradlew test
```

The `github` flavor is the self-updating build. The `fdroid` flavor omits the self-updater and is intended for
F-Droid. Release signing reads `NEAUX_KEYSTORE`, `NEAUX_KEYSTORE_PASSWORD`, `NEAUX_KEY_ALIAS` and
`NEAUX_KEY_PASSWORD`; the older `BUDDY_*` names remain as fallbacks.

## Verified desktop build

This workspace has no Android Studio and no `/dev/kvm`, so the verified path is the direct SDK toolchain:

```sh
./tools/build-desktop.sh github
```

It runs `aapt2`, `javac`, `d8`, `apksigner` and `zipalign` directly and writes `build/neaux-debug.apk`
(package `app.neaux.assistant`, version `0.2.0`, versionCode `3`). The debug APK is signed with the local debug key
(`CN=Neaux`).

Record new build and test results in `STATUS.md`.

## Checks after a rebrand

- `applicationId`, `namespace` and package declarations agree.
- Manifest activity, service and provider names resolve.
- Resource names and launcher icons resolve.
- `LICENSE`, `NOTICE` and upstream attribution are preserved.
- DGAF warnings cannot be bypassed from the UI.
- No secrets or tokens are written to logs, prompts or exports.
