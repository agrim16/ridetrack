# RideTrack

Android cycling GPS tracker built with Kotlin and Jetpack Compose.

## Features
- Live Google Maps view and route polyline
- GPS ride recording in a foreground service (continues while music/other apps are open)
- Live distance, speed and elapsed time
- Local ride history
- GPX export using Android's save-file picker
- Settings page with permission guide and GitHub release update checker

## Google Maps setup
The app needs a Google Maps Platform API key for map tiles. Create a key in Google Cloud Console, enable **Maps SDK for Android**, and configure Android app restrictions using package name `com.agrim.ridetrack` and your signing certificate SHA-1. Enable billing for the Google Maps Platform project; usage may be covered by the applicable free monthly usage allowance, but Google requires a billing account.

Add the key to GitHub:
1. Open repository Settings → Secrets and variables → Actions.
2. Choose **New repository secret**.
3. Name it `MAPS_API_KEY` and paste the API key as the value.
4. Run the Android APK workflow again.

Without this secret, GPS tracking still works but Google map tiles will not load.

## Permissions
- Precise/approximate location: required to collect GPS points.
- Notifications: recommended for the persistent foreground recording notification.
- Background location ("Allow all the time"): not requested. Start a ride while the app is visible; Android's location foreground service continues the active ride while another app is in use.
- Battery: if the device stops the service, set RideTrack battery usage to Unrestricted.

## Build
GitHub Actions builds a debug APK on pushes to `main`. Download the `RideTrack-debug` artifact from the workflow run.

To publish a release, push a version tag such as `v0.2.0`. The workflow attaches `RideTrack.apk` to a GitHub Release, which the in-app update checker can find.

**Signing note:** CI debug APKs are signed with a temporary runner-generated debug key. For a later APK to install over an existing CI build, it must be signed with the same persistent key. Until a persistent signing keystore is configured as GitHub Actions secrets, Android may require uninstalling the previous app before installing a later build. Uninstalling removes locally saved rides; export important GPX files first.
