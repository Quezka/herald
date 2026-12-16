# Herald

## what
android app: ai calls people for user ; local llm ; kotlin + compose ; minSdk `26` ; pkg `io.github.quezka.herald`
started `2026-12-14` ; github `Quezka/herald` (public, gpl 3) ; remote `origin`

## build
`JAVA_HOME=~/.local/share/android-dev/jdk17 ANDROID_HOME=~/.local/share/android-dev/sdk ./gradlew --max-workers=2 assembleDebug testDebugUnitTest`
gradle `9.6.0` + agp `9.5.3` (built-in kotlin) + kgp `2.4.20` + ksp `2.3.15` ; compileSdk `37` <- appfunctions `1.0.0` need it
! one build at a time ; jvm `-Xmx2g` ; laptop 14 GB
! no adb install | taps on user phone

## release
bump `versionName` + `versionCode` @ `app/build.gradle.kts` ; `CHANGELOG.md` `## [x.y.z] - date` (normal english, user-facing)
tag `vX.Y.Z` -> push tag alone -> ci `.github/workflows/build.yml` -> signed `herald-<v>.apk` + gh release (notes <- changelog)
! never move pushed tag ; ci fail -> fix + new patch ver
keystore = `~/.local/share/android-dev/keys/herald-release.jks` ; pw + alias @ `herald-release.txt` same dir (`keystore.properties` format)
! lose key -> no update of installed copies
gh secrets: `HERALD_KEYSTORE_B64` `HERALD_KEYSTORE_PASSWORD` `HERALD_KEY_ALIAS`
local signed build: copy `herald-release.txt` -> `keystore.properties` @ repo root (git-ignored) -> `assembleRelease` -> rm it

## layers (arch test = `ArchitectureTest`, scans imports)
`domain/` = pure kotlin: model, ports (`CallAudioChannel`, `PhoneLine`, `LocalLlm`, ...), `ConversationMachine`, `ContactMatcher`, `PromptBuilder`, `RequestParser`
`application/` -> domain only: `CallSession` (drives machine), `CallCoordinator` (live state + save + summary), `SubmitCall`, `ResolveContact`, ports `CallLauncher` `UserNotifier` `LlmProvider` `ModelImporter`
`infra/` -> application + domain: telephony, `SpeakerphoneChannel`, llm (nano + mediapipe), room db, prefs, `CallService` fgs, notifier
`presentation/` -> application + domain: compose ui, `MainActivity`, `entry/HeraldFunctions` (app functions), `entry/IncomingRequest`
`HeraldApp.kt` (root pkg) = composition root ; only place wiring infra
presentation gets services via `HeraldServicesOwner` (app interface) <- !import infra
intent extra keys duplicated `infra/notify/Extras` + `presentation/entry/IncomingRequest` <- keep same

## call flow
`SubmitCall` -> confirm? -> `CallLauncher` -> `CallService` -> `CallCoordinator.run` -> `CallSession.run`
machine: one event -> one action ; user cmd | remote idle race current step via `select`
opener ! disclose ai (eu ai act) ; end token `[FINE]` ; limits `6` turns | `180s` ; `2` silences -> bye

## risks
stt service = shared: `checkRecognitionSupport` in call -> err `11` -> deaf ; guard = `coordinator.busy` + new recognizer on `11` (seen pixel 9 2026-12-16)
ring tone -> fake stt partial + err `7` -> `heardOnError` drops it
audio = speaker + mic <- android blocks call audio for 3rd-party ; echo | noise
outgoing offhook != answered -> wait voice | "answered" tap | `40s`
stt during cell call ? may get silenced mic on some builds -> test on pixel first
mic fgs !start from background -> gemini path w/ confirm off may fail ; confirm on = safe
gemini link detail: `docs/agents/gemini.md`

## look
m3 tonal, manrope, indigo `#5b5bd6` | `#8182f0`, text +2sp vs suite, plain bg, no gradient
ui strings: `values/` = italian (default) ; `values-en/` = english
