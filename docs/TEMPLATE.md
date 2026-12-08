# Game template (Export APK)

"Export APK" in the editor does not compile the engine. It takes a **prebuilt template** that lives in the
editor's assets, adds the project, a manifest and an icon, and signs the result:

| Asset in `app/src/main/assets` | What it is |
|---|---|
| `files/template.zip` | the template APK without `AndroidManifest.xml` and signature (classes.dex, resources.arsc, native libs, engine assets) |
| `java/manifest.xml` | the template's real manifest as text with placeholders `%1$s` versionCode, `%2$s` versionName, `%3$s` package, `%4$s` app name, `%5$s` orientation (0 landscape / 1 portrait) |
| `java/game.zip` | compiled runtime classes; the on-phone compiler uses it as class path (`addition.jar`) |
| `java/template.version` | hash of everything the template is made of; used to detect a stale template |
| `files/template_ads.zip` | `ads1.dex`, `ads2.dex`...: the AdMob SDK and `com.star4droid.template.ads.admob`, added to a game only when its project has ads on (see *Ads* below) |

**Nobody edits these files by hand.** They are generated.

## Where the template comes from

```
app/src/main/java/...   (runtime classes shared by the editor and the games, listed in template/runtime-sources.txt)
        │  copied by Gradle task :template:syncRuntimeSources
        ▼
:template  (Android application module, package com.star4droid.template)
        │  ./gradlew :template:assembleRelease      → template-release-unsigned.apk
        ▼
tools/make_template.py build                        → the four assets above
tools/verify_template.py                            → safety checks
```

* `template/runtime-sources.txt` is the single list of shared runtime sources
  (`com/star4droid/template/**`, `ElementDefs/**`, `Helpers/rtl/**`, `Helpers/Pair.java`, gdx `StringBuilder`).
  The editor keeps compiling them as part of `:app`; the template compiles the very same files, so they can't drift apart.
* Files that only the template has live in `template/src/main` (manifest, resources, `Star2dApp`, `DebugActivity`,
  `FileUtil`, `Logger`, and a slim `Helpers/Project`). If a runtime class starts using another `Project` method,
  the template build fails to compile until it is added to the slim class.
* The manifest of `template/src/main/AndroidManifest.xml` is turned into `java/manifest.xml` automatically
  (placeholders, unique permission/provider names per game). The label must stay `TPL_APP_LABEL`.
* `android.enableResourceOptimizations=false` (gradle.properties) keeps real resource paths: the exporter replaces
  the icon at `res/drawable/icon.jpg`.

## Rebuilding

* **Automatic:** when a commit on `master` touches the runtime sources, `template/`, or the tools, the workflow
  **Build game template** builds the template and pushes the four files to `master` (`Rebuild game template [skip ci]`).
  If `template.version` already matches the sources it does nothing.
* **Manual (GitHub):** Actions → *Build game template* → *Run workflow* (tick *force* to rebuild anyway).
* **Manual (local):**
  ```
  ./gradlew :template:assembleRelease -PnoAds && ./gradlew :template:keepNoAdsApk
  ./gradlew :template:assembleRelease && ./gradlew :template:splitAdsDex
  python3 tools/make_template.py build      # needs ANDROID_HOME for aapt2
  python3 tools/verify_template.py
  ```
  then commit the four files.
* `python3 tools/make_template.py check` tells whether the committed template is older than the sources.
  Pull requests get a warning (not a failure) when it is; the rebuild happens after the merge.

## Safety checks (`tools/verify_template.py`)

* `resources.arsc` is stored (required by Android 11+), no manifest/signature inside, dex + 4 ABIs of the native libs present,
  `res/drawable/icon.jpg` present.
* Every class of `game.zip` exists in the template's dex, class files are readable by the on-phone compiler (version ≤ 52),
  `GroupDef`, `GroupItem`, `Pair`, `Project` are there.
* The manifest is filled with sample values, encoded with the **same AXML encoder the editor uses**, glued to
  `template.zip`, and read back with `aapt2` (package, version, label, launcher activity, orientation 0/1,
  icon and theme ids really exist in `resources.arsc`, unique provider authority).
* `template.version` equals the hash of the sources.

## Changing the template

* New runtime class that games need → put it under one of the patterns in `template/runtime-sources.txt` (or add a pattern).
* New permission/activity for exported games → `template/src/main/AndroidManifest.xml`.
* New engine asset (fonts, images) → `template/src/main/assets/`.
* New dependency (library) → `template/build.gradle`.

Merge to `master`, the workflow does the rest. Exported games keep working with an older editor because the template
is part of the editor build; an editor update brings the new template with it.

## Scenes inside the APK
Export (and `tools/ci/make_game.py`) adds `dex/scenes.dex` to the APK as `classes<N+1>.dex` (N = the last `classes*.dex` of the template, so `classes3.dex`).
`StageImp.getFromDex` first tries `Class.forName("com.star4droid.Game.<scene>")`; when the class is not in the APK (running from the editor) it falls back to the `DexClassLoader` over `dex/scenes.dex`.

## Ads
Games can show AdMob ads (`com.star4droid.template.ads.Ads`, blocks of the *Ads* category, settings in the project's `ads.json`).
To keep games without ads small and free of ad permissions, the SDK is not in `template.zip`:

1. The template is built twice: without AdMob (`-PnoAds`, the AdMob backend is left out of the sources) and with it.
2. `template/tools/SplitAdsDex.java` (dexlib2) keeps in the template's dexes every class of the build without ads and
   moves the rest into `ads*.dex`. A class that stays and names a moved class brings it back, again and again, so a game
   without the ads dex never misses a class. Nothing outside `com.star4droid.template.ads.admob` may name that package:
   `Ads` loads `AdMobBackend` with `Class.forName` (the split fails otherwise).
3. `make_template.py` writes the parts of the manifest that only AdMob needs (its activities, providers, services,
   `AD_ID` and AdServices permissions, WorkManager, `<queries>`) between `<!--ADS-->` and `<!--/ADS-->` lines, plus the
   `APPLICATION_ID` meta-data with the value `ADMOB_APP_ID`.
4. On export, `ExportThread` removes those parts when the project has ads off; with ads on it keeps them, puts the
   project's app id in, and adds the `ads*.dex` as the next `classesN.dex` (before the scenes dex).

AdMob needs Android 7 (API 24); games keep minSdk 21 (`tools:overrideLibrary` in the template manifest) and `Ads`
stays off below API 24.
