# Tokin Scanner

Tokin Scanner is an Android app for the Keyence BT-A500. It includes barcode workflows for Product Counting, Picking, Packing, Anode Material, and PLP Label Confirmation.

## Build

Open the project with JDK 17 or newer and Android SDK 34. Get the Keyence Java SDK separately and specify its JAR with `keyence.sdk.jar` in the root `local.properties`. You can also place it at `app/libs/keyence-sdk.jar`.

Use the Gradle wrapper to build and run the unit tests. On Windows, run `.\gradlew.bat assembleDebug testDebugUnitTest`.

## Database configuration

On an authorized development machine, set these properties in the root `local.properties`. The file is ignored by Git.

```properties
tokin.db.host=
tokin.db.production=
tokin.db.warehouse=
tokin.db.user=
tokin.db.password=
```

Database connections remain unavailable until the relevant values are configured. Builds made with credentials contain those values and should stay within the authorized deployment environment.

## Assets

- The Workbench and scan screens use [Lato](https://github.com/google/fonts/tree/main/ofl/lato). Its SIL Open Font License is in the app's assets.
- The [startup chime](https://sfxmint.com/sounds/ui-app-open-33) is SFXMint's two-note sound #33 under CC0.
