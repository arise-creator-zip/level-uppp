# PROJECT ARISE — Black & Gold Hunter System

Native Android starter app for Pixel 8 / Android, built with Kotlin and Jetpack Compose.

## Included in this build
- Black-and-gold visual theme and five navigation tabs: Home, Run, Gym, Quests, Profile.
- Game-style hunter profile with XP and level progression.
- Multiple local profiles on the same device. Each profile has separate workout logs, run history, quests, XP, and body measurements.
- Create and switch profiles from Profile → Player Account.
- GPS run recording while the app is open, with elapsed time, distance, pace, GPS points and a route trace preview.
- Gym exercise logging with sets, reps, load/notes and history.
- Height and weight measurement entries with a dated history.
- Basic nutrition guidance focused on balanced meals and training recovery; no restrictive calorie targets.
- Local persistence using Android SharedPreferences.

## Important limitations
- Profiles are local to this phone. This is not online registration, cloud accounts, or multi-device syncing. Other people can use separate profiles on the same installed device.
- GPS recording requires location permission and the app to remain open. Background tracking is not implemented.
- The route is a trace preview, not a street map.
- Samsung Health / Health Connect import, steps, heart-rate history, automatic Watch8 sync, and cloud backup are not implemented in this build.
- No APK has been built or tested on a physical device as part of this package creation.

## Build a debug APK with GitHub Actions
1. Create a GitHub repository and upload the contents of this folder to its root.
2. Open **Actions** and run **Build PROJECT ARISE APK** (or push to `main`).
3. Download the `project-arise-debug-apk` artifact from the completed workflow run.
4. Extract `app-debug.apk`, transfer it to the Pixel 8, and install it. Only install APKs built from your own repository.

## Device sync roadmap
Galaxy Watch8 → Samsung Health → Health Connect → PROJECT ARISE. Health Connect permissions and import code still need to be implemented and tested.
