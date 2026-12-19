# Calculator Expressive

Minimal Material 3 Expressive calculator app (WebView wrapper around a single-file HTML/CSS/JS calculator).

## Build

Requires Android SDK (platform 34, build-tools 34.0.0) and JDK 17.

```bash
export ANDROID_HOME=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk-17
./gradlew assembleRelease
```

The unsigned APK will be at `app/build/outputs/apk/release/app-release-unsigned.apk`.
