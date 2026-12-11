# Udyneos Browser: plan for 0.2

## What 0.2 is for

A browser you can use every day on your phone. It should look and behave like Safari, block ads and trackers on its own, download files with several connections at once, and tell you plainly which Chrome extensions will work in it.

## Where things stand (0.1.2)

The Rust core has 20 passing tests: ad block, secure DNS, the local DNS proxy, and the download engine with pause, resume and restart recovery.

The Android app has never been built or run. The Kotlin code (about 3,000 lines) passes a syntax check, but nothing has compiled it against the Android SDK, and no one has opened it on a phone. The CI build reached the signing step before the last fix and has not been run since. Everything in this plan that touches the app is unproven until that changes.

0.1.1 added the support status in the extension list, installing from a list, tab restore, find in page, per-site blocking and the Safari-style layout. 0.1.2 added animations, swipe between tabs, the exit prompt, a floating address bar, a theme choice and an optional media download button. The details are in [CHANGELOG.md](CHANGELOG.md).

## How versions work

Every update gets a number: 0.1.2, 0.1.3 and so on, each with a changelog entry and a short "What's new" in Settings. The version becomes 0.2 when the first item below is done and the second is at least measured.

## Work for 0.2, in order

1. Get the app running. Fix whatever the first full CI build reports, install the APK on a phone, then open five different sites, download a large file, pause and resume it, and play a downloaded video. Nothing else starts before this works.
2. Measure the APK. The target is 8 to 15 MB for arm64. If it is larger, look at the Rust dependencies first (the TLS and DNS crates) and at what Media3 pulls in.
3. Decide how far the extension runtime goes. Today it runs content scripts, popups and a small part of the Chrome API. The YouTube downloader and the ad block extension you use have not been checked, because I have not seen their manifests. Send me their names or files and I will list the exact APIs they call. If they need a background service worker, the cost is a hidden WebView that hosts it, which is a large piece of work. If they only need content scripts, 0.2 can skip it.
4. Make the extension list useful. Host a real list file, fill it with extensions known to run, and keep the declared support in step with what the installer finds after the download.
5. Finish the Safari layout. Swipe between tabs, a favorites grid on the start page, and a check of dark mode and small screens.
6. Close the security gaps. The local DNS proxy accepts connections from any app on the phone, camera and microphone requests from pages are denied for every site, and the app has no way to inspect a certificate error beyond blocking the page.

## Not in 0.2

Sync between devices, an iOS or desktop version, a custom page engine, and support for every Chrome API. The WebView that Android ships stays the engine, so engine security fixes arrive through system updates.

## What would count as failure

An APK over 25 MB. Any network call the person did not ask for, apart from the filter list update they start themselves. An extension that installs, shows as supported, and then does nothing without saying why.

## Open questions for you

- Which extensions must work on day one, and can you share their files or links?
- Where should the extension list live, and who adds to it?
- Should the app text be in Indonesian, English, or both? It is English now.
