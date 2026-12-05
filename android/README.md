# DegenView Android (Jetpack Compose + Rust Core)

Interface Android native en **Kotlin + Jetpack Compose** connectée au cœur moteur Rust de DegenView (`degenview-market-core`, `degenview-market`, `degenview-chart-core`) via **UniFFI** (`crates/android-ffi`).

## Prérequis
1. **Rust** (>= 1.95) + cibles Android :
   ```bash
   rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
   cargo install cargo-ndk
   ```
2. **Android Studio** + **Android NDK** (variable `ANDROID_NDK_HOME` configurée).

## 1. Compiler le cœur Rust et générer les bindings Kotlin
Depuis la racine du dépôt :
```bash
./tools/build-android-ffi.sh
```
Ce script :
- compile `crates/android-ffi` en `.so` (`arm64-v8a`, `armeabi-v7a`, `x86_64`) dans `android/app/src/main/jniLibs/` ;
- génère les bindings Kotlin UniFFI dans `android/app/src/main/java/uniffi/degenview_android_ffi/`.

## 2. Ouvrir et lancer dans Android Studio
1. Ouvrez le dossier `android/` dans Android Studio.
2. Lancez l'application sur un émulateur ou appareil Android (API 26+).
3. Le badge en haut à droite affiche **`Rust FFI`** dès que la bibliothèque native `.so` est chargée (et **`Preview`** en mode aperçu sans `.so`).
