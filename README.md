# Tokin Scanner

Tokin NextGen is an Android scanner app for the KEYENCE BT-A500. It supports Product Counting, Picking, Packing, Anode Material and PLP Check. It installs alongside the original Tokin Scanner.

[System architecture and six Mermaid diagrams](https://github.com/akwaa2545-gif/NextgentVersion-Control/blob/main/docs/NextGen-System-Architecture.md) explain the scanner, SQL connections, QR activation and private update service. See the [dashboard repository](https://github.com/akwaa2545-gif/NextgentVersion-Control) for the Windows server and operator tools.

## Build 8 source

- After QR activation, NextGen refreshes the reader when the first scan field has focus. If setup fails after an update, it retries automatically and reconnects when the reader holds no app lock and has no saved sound settings.
- NextGen releases the reader when the Android installer takes focus and reacquires it if the operator cancels. The trigger stays disabled on Workbench.

- Regular NextGen waits for 60 seconds of inactivity on a focused Workbench before checking for an update. It checks focus and input again when the response arrives. Automatic prompts stay off scan screens and Options.
- **Later** returns to Workbench and defers automatic prompts for this app session. Tap **Options → Update status** for an immediate check.
- Every enabled **Clear** press in Packing asks for confirmation. **No** or Back keeps the current rows. **Yes** resets the request.
- A commit on GitHub does not publish an APK or change a private update feed.

## Build and test

Use JDK 17 or newer, Android SDK 34 and the separately supplied KEYENCE Java SDK. Set `keyence.sdk.jar` in the ignored root `local.properties`, use `-PkeyenceSdkJar` or place the SDK at `app/libs/keyence-sdk.jar`.

For an activation-capable private build, set the two environment variables below in your development environment. Use the HTTPS origin without a path or trailing slash, and the path to the independently verified public server certificate. Keep private keys and deployment settings outside Git.

```powershell
if (!$env:TOKIN_OTA_ORIGIN -or !$env:TOKIN_OTA_CERTIFICATE) {
    throw 'Set the private HTTPS origin and public certificate path first.'
}
.\gradlew.bat --offline :app:assembleNextgen :app:testNextgenUnitTest :app:lintNextgen `
    "-PtokinNextgenCode=8" `
    "-PtokinOtaOrigin=$env:TOKIN_OTA_ORIGIN" `
    "-PtokinOtaCertificate=$env:TOKIN_OTA_CERTIFICATE"
```

Omit `--offline` on the first build if Gradle needs to download dependencies. Pass the build number explicitly. The default Gradle values support older channels.

The output is `app/build/outputs/apk/nextgen/Tokin-NextGen.apk`. Its application ID is `com.sungsan.thaiscannerv1.nextgen`. This project uses the local Android debug signing configuration. Before staging any release, match the existing fleet signer and verify the package ID, version code and digest. An APK built with a different signing key cannot update an installed copy.

## Activation and updates

On a new scanner, install the regular APK and scan a fresh activation QR from the private dashboard. The app tests both SQL connections before saving the encrypted device profile. The NextGen variant overrides all five embedded database settings with empty values. Credentials from the original app's settings do not provision NextGen.

The private updater reads `/nextgen/regular/version.json` and downloads `/nextgen/regular/{build}/Tokin-NextGen.apk`. It checks the package size, SHA-256, application ID, version and signer. It rejects redirects. The pilot channel has its own application ID and feed. Plan server certificate rotation before expiry.

Use the dashboard to publish a staged build. Android asks the operator to approve installation. Confirm the new version on the device and check its last report after Workbench resumes. To replace a faulty release, publish corrected source as a higher build with the same signer.

The legacy GitHub channel remains available for previously configured clients. It cannot provision a new device through the private QR service. Do not use a default GitHub-channel build for new scanner enrollment.

## Lot display

Picking and Packing keep lots in request order. Unscanned and partial rows stay red until the remaining quantity reaches zero, then turn green. A blue edge marks the most recently updated lot. The scan header shows the current step and quantity progress.

## Original app configuration

The debug variant uses the original application ID. To build it on an authorized development machine, set these properties in the root `local.properties`. The file is ignored by Git.

```properties
tokin.db.host=
tokin.db.production=
tokin.db.warehouse=
tokin.db.user=
tokin.db.password=
```

Use .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest for that variant. Keep any builds with embedded settings inside the authorized deployment environment.

## Assets

- The Workbench and scan screens use [Lato](https://github.com/google/fonts/tree/main/ofl/lato). Its SIL Open Font License is in the app's assets.
- The [startup chime](https://sfxmint.com/sounds/ui-app-open-33) is SFXMint's two-note sound #33 under CC0.
