# RideTrack

Android cycling GPS tracker built with Kotlin and Jetpack Compose.

## Features
- Live OpenStreetMap view with your current position and recorded route
- GPS ride recording in a foreground service (continues while music/other apps are open)
- Live distance, speed and elapsed time
- Local ride history
- GPX export using Android's save-file picker
- Settings page with permission guide and GitHub release update checker

## Maps and costs
RideTrack uses OpenStreetMap tiles through the osmdroid library. No Google Maps API key, Google Cloud project, billing account, or payment method is required. Map tiles require an internet connection. OpenStreetMap data is © OpenStreetMap contributors; attribution is displayed on the map. The public tile service has a usage policy and is not intended for bulk/offline downloading.

## Permissions
- Precise/approximate location: required to collect GPS points.
- Internet: used to load map tiles and check for app updates.
- Notifications: recommended for the persistent foreground recording notification.
- Background location ("Allow all the time"): not requested. Start a ride while the app is visible; Android's location foreground service continues the active ride while another app is in use.
- Battery: if the device stops the service, set RideTrack battery usage to Unrestricted.

## Build
GitHub Actions builds a debug APK on pushes to `main`. Download the `RideTrack-debug` artifact from the workflow run.

To publish a release, push a version tag such as `v0.3.0`. The workflow attaches `RideTrack.apk` to a GitHub Release, which the in-app update checker can find.

**Signing note:** CI debug APKs are signed with a temporary runner-generated debug key. For a later APK to install over an existing CI build, it must be signed with the same persistent key. Until a persistent signing keystore is configured as GitHub Actions secrets, Android may require uninstalling the previous app before installing a later build. Uninstalling removes locally saved rides; export important GPX files first.
