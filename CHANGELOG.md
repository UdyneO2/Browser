# Changelog

Each update gets its own version number: 0.1.1, 0.1.2 and so on. 0.2 is planned in [plan.md](plan.md).

## 0.1.6

- Material 3 look in place of the glass and chart styling. Dark and light colour schemes use the tonal palette from the mockup (surface `#121318`, primary `#B6C4FF`, primary container `#334478`, tertiary `#EFB8C8`), and all type is sans-serif. Dynamic colour from the wallpaper is not included yet.
- The address bar is now a capsule: a search pill with the lock, address and reload button, above five labelled items (Back, Forward, Downloads with a badge for active downloads, Tabs with an active pill and tab count, Menu). Swipe on the capsule still switches tabs, and it still collapses to the host while scrolling.
- Share moved out of the bar into the menu, which the tune icon opens. The mockup labels that fifth item Settings. It opens the menu instead so bookmark, find, share and settings stay one tap apart.
- The start page is rebuilt as cards: favourites (your bookmarks, or four sample sites), a shield card with the number of trackers blocked this session and the active DNS, and a recently opened card from history. The mockup's reading list has no feature behind it yet, so history stands in.

## 0.1.5

- The app is now Browserm, package `com.udyneos.browserm`. The Kotlin sources moved to `app/src/main/java/com/udyneos/browserm`. The Rust crate and the UniFFI package keep the name `udyneos_core`, since users never see them. Saved files go to `Downloads/Browserm`.
- New launcher icon in glass style, with a light and a dark version (`drawable` and `drawable-night`) and a single-colour layer for themed icons on Android 13 and later. Whether the launcher switches between light and dark depends on the launcher.
- The package name changed, so Android treats this as a different app. Data from 0.1.x does not carry over, and the old app stays installed next to it.

## 0.1.4

- Fixed the build error from CI: the theme and motion setters in `Prefs.kt` had the same JVM signature as the generated property setters. They are now `chooseTheme` and `chooseMotion`.

## 0.1.3

- All app text is now Indonesian. Strings live in the Kotlin files for now, so a second language will need a move to string resources first.
- Long-press menu for links and images only opens for http and https addresses. Before, links such as `javascript:void(0)` or `#` on a site's own menus opened our dialog with a useless "open in new tab", and the long press was passed on to the page as well. Now the dialog replaces the page's handling only when it is shown. This is my reading of "the menu that appears on some sites". If you meant a different menu, tell me which site and what it looks like.

## 0.1.2

- Screens move with short animations: the page zooms into the tab grid, other screens slide in from the right. Sheets rise from the bottom and tabs slide sideways when you switch.
- Swipe left or right on the address bar to move between tabs.
- Back at the end of the history asks before closing the app. The prompt mentions running downloads and private tabs. It can be turned off in Settings.
- The address bar is now a floating rounded bar that narrows while you scroll.
- The start page has a soft gradient and a privacy report with the number of requests stopped in the session.
- Optional download button over pages that contain video or audio. It is off by default and can be turned on in Settings.
- Settings has a theme choice (system, light, dark) and an animation speed choice (smooth, fast, none).

## 0.1.1

- The extension list shows whether each extension is supported, partly supported or not supported, with the reason. Rules are in `Support.kt` and checked by `tools/SupportCheck.kt`.
- Extensions can be installed from a list at an https address. The format is in `catalog/extensions.example.json`.
- Open tabs come back after you close the app. Private tabs are never saved.
- Find in page.
- Ad blocking can be turned off for a single site, and the list of those sites is in Settings.
- New layout in the style of Safari: the address bar shrinks while you scroll, the toolbar order is Back, Forward, Share, Menu, Tabs, and tabs appear as page cards.

## 0.1

First build: Rust core (ad block, secure DNS, segmented downloads), Android app, experimental extension runtime.
