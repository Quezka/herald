## gemini link
api = `androidx.appfunctions:appfunctions:1.0.0` + ksp `appfunctions-compiler:1.0.0` (stable, maven google 2026-12)
aar need: compileSdk >= `37` ; agp >= `9.1` ; kotlin stdlib >= `2.2.20`
runtime: `AppFunctionService` = api `36` (android 16) ; older phone -> fn not exposed ; app still works

## how
`presentation/entry/HeraldFunctions.kt` = abstract `AppFunctionService` + `@AppFunctionServiceEntryPoint`
ksp -> `HeraldAppFunctionService` (same pkg) + asset `herald_functions.xml`
manifest: service + perm `BIND_APP_FUNCTION_SERVICE` + props `app_functions_schema.xsd` | `herald_functions.xml`
fns: `callContact(contactName, message)` + `callNumber(number, message)` ; kdoc = description gemini reads (`isDescribedByKDoc = true`)
ret = status str for agent: dialing | waiting confirm | many matches | not found | busy

## gap
? gemini app (google app) calls 3rd-party app functions only for allowlisted apps | trusted agents -> not verified on device
? fn runs in background -> mic fgs start blocked -> confirm default on => notification + user tap (fg) => safe path
? `startActivity` from fn = background activity start -> may be blocked ; notification stays as fallback
check on pixel: `adb shell cmd app_function list-app-functions` (if present) | gemini prompt "chiama mamma con herald ..."

## fallbacks (work w/o app functions)
share text -> `MainActivity` `ACTION_SEND` -> `RequestParser`
deep link `herald://call?to=..&msg=..`
static shortcut `new_call` (`res/xml/shortcuts.xml`)
gemini routine / assistant "open link" -> deep link
