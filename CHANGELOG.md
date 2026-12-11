# Changelog

Each update gets its own version number: 0.1.1, 0.1.2 and so on. 0.2 is planned in [plan.md](plan.md).

## 0.1.1

- The extension list shows whether each extension is supported, partly supported or not supported, with the reason. Rules are in `Support.kt` and checked by `tools/SupportCheck.kt`.
- Extensions can be installed from a list at an https address. The format is in `catalog/extensions.example.json`.
- Open tabs come back after you close the app. Private tabs are never saved.
- Find in page.
- Ad blocking can be turned off for a single site, and the list of those sites is in Settings.
- New layout in the style of Safari: the address bar shrinks while you scroll, the toolbar order is Back, Forward, Share, Menu, Tabs, and tabs appear as page cards.

## 0.1

First build: Rust core (ad block, secure DNS, segmented downloads), Android app, experimental extension runtime.
