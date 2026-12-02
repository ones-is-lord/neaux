# Android Studio / Build Notes

## Open in Android Studio
1. `File > Open` and select `/sdcard/mr. Anderson/neaux` (or cloned repo path).
2. Use **JDK 17**.
3. Install Android SDK Platform 36 and required build tools.
4. Let Gradle sync; if AGP/plugin updates are needed, update carefully and test.

## Commands
```bash
./gradlew :app:assembleDebug
./gradlew :app:lint
./gradlew test
```

## Neaux-specific checks after rebrand
- package name/applicationId/namespace consistency
- manifest service/activity names
- resource names and icons
- Buddy attribution preserved
- DGAF warning flow cannot be bypassed
- no secrets/logging leaks

## Current environment note
This scaffold was created in a Linux shell; full Gradle build may require Android SDK dependencies not present here. Record build output in `STATUS.md`.
