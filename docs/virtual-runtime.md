# Virtual Runtime

## Current integration

AppForRF now calls the BlackBox-derived runtime instead of copying an APK and pretending it can execute it. Importing an installed app creates a new virtual user, installs the package into that user, and stores the virtual user ID in the dashboard profile. Launch resolves the guest launcher through BlackBox and starts a proxy activity in the guest process.

The runtime pieces are:

- `BPackageManagerService` and `BPackageInstallerService` for virtual package/data state.
- `BActivityManagerService` and proxy activities for lifecycle/task routing.
- `BActivityThread` for guest classloader, `Application`, resources, and provider setup.
- Binder and filesystem hooks for calls made from a guest process.
- `BlackBoxCloneEngine` as the narrow AppForRF adapter.

## Deliberate exclusions

The native spoofing and anti-detection translation units are not part of the AppForRF native build. Device identity spoofing, fake location, integrity bypass, and host-app fallback are outside this project’s clone scope.

## Compatibility boundary

This is an app-level virtual runtime, not an Android user/profile. It must be tested on the target Android build and ABI. The current upstream installer handles a base APK; Play-delivered split APK bundles need a bundle-aware installer before TikTok can be considered supported. Google Play services are not bundled by AppForRF.
