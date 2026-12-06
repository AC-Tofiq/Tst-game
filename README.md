# Shadow Ninja — Android game

A small, original 2D side-scrolling ninja platformer built with Kotlin and Android Canvas. It is inspired by the broad side-scrolling action-platformer genre; it does not use Ninja Arashi code, art, audio, characters, or level data.

## Play

- Hold **◀ / ▶** on the left side to move.
- Tap **JUMP** to jump over gaps and reach raised platforms.
- Tap **HIT** near an enemy to defeat it.
- Collect the gold coins, avoid spikes and enemies, and reach the glowing gate.
- You have three hearts. When the run ends, tap **PLAY AGAIN**.

The game runs in landscape and uses vector-style shapes drawn in code, so no external art assets or network permissions are required.

## Build the APK on GitHub (no local Android Studio or SDK)

1. Create a new GitHub repository.
2. Upload the contents of this folder to the repository root (including the hidden `.github` folder).
3. Push to `main` or `master`, or open **Actions → Android Debug APK → Run workflow**.
4. Open the completed workflow run, scroll to **Artifacts**, and download `shadow-ninja-debug-apk`.
5. Unzip the artifact to get `app-debug.apk`.

The workflow runs on `ubuntu-latest`, installs Temurin Java 17, Node.js 20, Android SDK platform/build tools 35, and Gradle 8.9, then runs `./gradlew assembleDebug` and uploads the APK.

## Project structure

```text
.
├── .github/workflows/main.yml
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/shadowninja/MainActivity.kt
│       └── res/values/styles.xml
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle.kts
```

## Local build (optional)

The cloud workflow is the intended build path. For a local build, install JDK 17, Android SDK 35, and Gradle 8.9+, then run:

```bash
chmod +x ./gradlew
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

> Note: `gradlew` is a lightweight launcher that delegates to the Gradle 8.9 installation provided by GitHub Actions. The workflow installs Gradle before invoking it; this repository intentionally does not include the binary Gradle wrapper JAR.
