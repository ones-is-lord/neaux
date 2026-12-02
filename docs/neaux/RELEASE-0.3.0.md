# Neaux 0.3.0 — release notes and tester guide

This is the first Neaux release that can install and run a small language model without asking the user to set up
Alpine first. It also fixes the false “no available storage” error, makes the model folder visible and movable across
storage volumes, adds a background setup gateway, adds durable agent memory, and gives the workstation another pass of
visual depth.

The release APK is available from
[GitHub Releases](https://github.com/ones-is-lord/neaux/releases/tag/v0.3.0) and in the local build folder:

```text
build/neaux-0.3.0-release.apk
package app.neaux.assistant
versionName 0.3.0
versionCode 4
SHA-256 2b22a9687bf435a21483d071be005a5b875899cd063f525d2f9977aa092be24a
```

It is signed with the local `CN=Neaux` key, zipaligned, and verified with APK Signature Scheme v2.

## Why model installation used to fail

The old free-space check asked Android how much space was left in Neaux’s Linux root. On a fresh install that folder
did not exist yet, so the check could report almost no space even when the phone had plenty. The download then stopped
before it started and the UI showed a storage error.

Neaux now resolves storage in this order:

1. A saved model folder, if it still exists and is writable.
2. The user-visible shared folder `Neaux/models` when all-files access is granted.
3. A raw removable volume such as an SD card when all-files access is granted.
4. The app-specific external files folder on the phone or SD card.
5. The app’s internal files folder as a last resort.

Free-space checks run against that real, existing folder with `StatFs`. The engine has its own check against app
internal storage, because Android will not execute a downloaded binary from removable storage. The result is that a
model download no longer fails just because a Linux folder has not been created.

## What is new in 0.3.0

### Direct model and engine downloads

The model and the llama.cpp engine now download directly in Android. The old path depended on `onphone-get` inside
Alpine, which meant a model install could fail before the backend was ready. The new path:

- downloads the official llama.cpp Android archive from the llama.cpp GitHub release;
- downloads the GGUF model from Hugging Face, or from a URL the user picked in the model library;
- runs the two downloads in parallel;
- resumes a `.part` file with an HTTP `Range` request;
- sends a saved Hugging Face token as a bearer header for gated repositories;
- verifies the published SHA-256 before putting a file in place;
- unpacks the engine into app storage and makes `llama-server` executable;
- starts the engine through Android’s own linker, so no Linux install is required for a local model.

The default fast track is Qwen2.5 0.5B plus the Snapdragon llama.cpp build. It is deliberately small: about 491 MB for
the model and about 68 MB for the compressed engine. The release notes were written after downloading both files and
matching their SHA-256 values against the published values.

### A storage folder the user can find and move

The model library now has a **MODEL STORAGE** card. It shows:

- the active volume label, such as `SHARED INTERNAL`, `APP EXTERNAL` or `EXTERNAL 1234-ABCD`;
- the exact folder path;
- free and total space;
- a **SWITCH VOLUME** button that cycles through every writable volume Neaux can see.

When all-files access is granted, Neaux uses the shared `Neaux/models` folder, so models are visible to a file manager
and survive an app reinstall. When all-files access is not granted, it uses the app-specific external folder. If an SD
card is mounted and visible, its raw `Neaux/models` folder is included in the switch list. New downloads go to the
selected volume; existing models are still found on any known volume.

The app creates the model folder and an `.incoming` subfolder at service start, so the folder exists before the first
download preflight.

### Background dependency gateway

After onboarding, Neaux checks for missing dependencies in the background:

- if Alpine is missing, it downloads and verifies it on an unmetered network;
- if the llama.cpp engine is missing and a local model is in use, it downloads it in the background;
- if the backend is ready, it enables the built-in browser MCP and installs Chromium;
- it does not override a user who later turns the browser off.

The manual buttons in the model library still work on mobile data. The automatic gateway waits for Wi-Fi so it does not
surprise a user with a large mobile-data charge.

### Built-in MCP tools and durable memory

Every agent now gets three built-in capabilities without adding a remote MCP server or a token:

- **device control** through Neaux’s accessibility tools;
- **browser automation** through the Chromium-backed `browser_*` tools, using Playwright-style snapshots and actions;
- **memory** through `memory_save`, `memory_search`, `memory_list` and `memory_delete`.

Memory is stored in Neaux’s private app storage as JSON. Saved facts are included at the top of the next agent run’s
instructions, so the agent can remember a user’s preferences, people, projects and devices. The tools explicitly tell
the agent not to save passwords, one-time codes, payment details or private keys.

The browser implementation is Neaux’s existing Chromium toolset, not a bundled Node Playwright server. Playwright’s
glibc browser downloads do not run in the Alpine/musl backend, so the app exposes the same style of browser automation
through the Chromium that it can actually run on the phone.

### UI V2 detail and depth

The second UI pass adds detail without turning the screen into a noisy dashboard:

- chamfered frames now draw a two-layer soft shadow, an inner top highlight and micro corner ticks;
- panel headers carry a short serial and status, and panel footers carry an `AUTO // id // LIVE` line;
- cards use Android elevation for a quiet sense of depth;
- the ASCII hero has a subtle radial halo and a shadowed frame;
- storage, fast-track and model cards use the same visual language as the rest of the workstation.

### Smaller fixes and review pass

- Device-fit estimates now read free space from external storage, matching where models are actually written.
- Hugging Face download preflight includes the engine size when the engine is not installed yet.
- A partial model download is counted against the required space, so a resumed download is not rejected unnecessarily.
- The engine install avoids copying a file onto itself, which could truncate `llama-server` on archives with a
  top-level `bin` folder.
- Engine archives are pruned after extraction so the old unpacked tree does not stay around using storage.
- The model library and onboarding fast-track card show engine and model progress separately.
- Browser preference is remembered; automatic setup only makes the first choice.

## How to test this build

1. Copy `build/neaux-0.3.0-release.apk` to the phone and install it.
2. If a previous Neaux build was signed with a different key, uninstall that build first. This build uses the local
   `CN=Neaux` certificate.
3. Complete the permissions wizard. Accessibility, overlay, notifications and unrestricted battery are required before
   setup continues; the other permissions are requested in the same flow.
4. Open **Models** and check the **MODEL STORAGE** card. Confirm the path, free space and volume label are sensible.
5. Tap **SWITCH VOLUME** and confirm the path changes. Switch back to the volume you want.
6. Tap **FAST TRACK // DOWNLOAD BOTH NOW**. The engine and Qwen2.5 0.5B should download in parallel, then the model
   should appear as ready.
7. Start a chat and send a short prompt. Confirm the local engine answers.
8. Ask the agent to remember something, then start a new chat and ask it to recall it. The memory tools should be in
   the tool list and the saved fact should appear in the next run.
9. Open **MCP** and confirm the built-in `phone` server is listed as automatic. If the backend is ready, confirm the
   browser tools appear.
10. Check the workstation and model library on both a narrow phone layout and a wide/tablet layout for the new frame
    shadows and card depth.

## What was verified here

- `./tools/build-desktop.sh github` completed and produced the debug APK.
- `./gradlew :app:assembleGithubRelease` completed with release signing.
- `./gradlew :app:lintGithubDebug` completed with 0 errors.
- The release APK is zipaligned and verifies with APK Signature Scheme v2.
- Qwen2.5 0.5B downloaded and matched SHA-256 `74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db`.
- The llama.cpp Snapdragon archive downloaded and matched SHA-256 `e836a0eca9116079a9293b222bcbc668bc8f5f8806bb878fcde5508d0da78fb8`.
- Hugging Face model URLs and sizes were checked with the live API.

No Android device or emulator is available in this environment, so this is not a runtime UI test. The tester should
treat the checklist above as the acceptance path.

## Attribution

Neaux is a fork of [ghorbelhamdi/buddy-android](https://github.com/ghorbelhamdi/buddy-android), licensed under
Apache-2.0. The upstream `LICENSE`, `NOTICE` and attribution files are preserved. Neaux modifications are Copyright
2026 Neaux contributors.
