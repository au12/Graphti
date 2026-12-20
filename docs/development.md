# Development

## Layout

| Path | What |
|---|---|
| `core/` | The emulator core as a C API (`src/graphti_core.h`) over the vendored Wabbitemu core, with host tests. |
| `core/demo-rom/` | The generator for the built-in key-test ROM. |
| `app/` | The Android app (Kotlin, Jetpack Compose) and the JNI bridge in `src/main/cpp`. |
| `tools/` | Generators for the built-in themes and the icon. |
| `docs/` | These pages and the README pictures. |

## Building

You need JDK 17 or newer, the Android SDK with platform 36, NDK 28.2.13676358 and CMake 3.22.1, plus a
host C++ compiler and CMake for the tests.

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug           # app/build/outputs/apk/debug/app-debug.apk
```

Setting up the SDK from nothing:

```sh
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" "ndk;28.2.13676358" "cmake;3.22.1"
```

## Tests

```sh
cmake -S core -B /tmp/core && cmake --build /tmp/core && /tmp/core/core_tests /tmp    # the core by itself
./gradlew testDebugUnitTest                                                           # everything else
```

The Gradle tests build the core for the machine they run on (`app/build/host-core`) and load it through
the same JNI bridge the app uses, so `EmulatorTest` drives the real core through the app's own Kotlin
classes. No test needs a calculator ROM: they boot the built-in demo ROM, which contains no TI code.

Nothing in the repository or in CI may contain TI's ROM or operating system. Behaviour that depends on the
real OS is checked on a device.

## Pictures in the README

```sh
./gradlew testDebugUnitTest -Pscreenshots
```

`ScreenshotTest` draws each built-in faceplate with a made-up screen and writes
`docs/screenshots/mobile-*.png`. Run it after any change to how the faceplate looks.

## Generated files

- `core/src/demo_rom.h` from `python3 core/demo-rom/make_demo_rom.py > core/src/demo_rom.h`
- `app/src/main/assets/themes/*.json` from `python3 tools/make_themes.py`
- `icon.svg`, `icon.png` and the launcher drawables from `python3 tools/make_icon.py` (needs Pillow)

CI fails if the first two are out of date.

## Releases

A release is a commit on `main` that changes `VERSION` and adds a `## vX.Y.Z — date` section to
`CHANGELOG.md`. The Build workflow tests, builds the APK, creates the tag and publishes the GitHub
release. Run the Android workflow by hand to try a build between releases.

Release APKs are signed when the repository has the secrets `ANDROID_KEYSTORE_BASE64`,
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Without them the build warns
and signs with a throwaway key, which cannot update an installed copy.
