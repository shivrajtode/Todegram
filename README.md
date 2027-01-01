<p align="center">
  <img src="assets/banner.svg" alt="Todegram — A fast Telegram client for Android" width="100%">
</p>

<p align="center">
  <a href="https://github.com/shivrajtode/Todegram/releases/latest"><img src="https://img.shields.io/github/v/release/shivrajtode/Todegram?style=flat-square&color=2ea6ff" alt="Latest release"></a>
  <a href="https://github.com/shivrajtode/Todegram/releases"><img src="https://img.shields.io/github/downloads/shivrajtode/Todegram/total?style=flat-square&color=2ea6ff" alt="Downloads"></a>
  <img src="https://img.shields.io/badge/platform-Android-2ea6ff?style=flat-square" alt="Platform: Android">
  <img src="https://img.shields.io/badge/license-GPL%20v2%20%2F%20MIT-2ea6ff?style=flat-square" alt="License: GPL v2 / MIT">
</p>

**Todegram** is a fast, feature-rich Telegram client for Android. It is built on the
[Inugram](https://github.com/desu-inugram/Inugram) patchset applied to Telegram Android,
with Todegram branding and extra features focused on privacy, downloads and speed —
Ghost Mode, Download by Link, 20 app icons, and more.

## Features

### Ghost Mode

Control what other people can see, all from **Todegram Settings → Ghost Mode**:

- **Fully ghost** — turn every Ghost Mode option on with one switch
- **Hide read receipts** — chats look unread to the sender
- **Mark read when you send** — sending a message marks the chat as read
- **Hide online status** — others see you as "last seen recently"
- **Hide typing** — no "typing…" indicator in chats
- **Hide story views** — view stories without being listed
- **Hide voice-message listened** — no listened mark on voice messages
- **Exceptions** — pick people Ghost Mode does not apply to; they always see your real
  online status, read receipts and typing

### Downloads

- **Download by Link** — paste a public or private `t.me` message link and the file
  downloads directly, without opening the chat. Downloads run in the background with
  separate **Downloading**, **Paused** and **Downloaded** sections, and you can
  **pause**, **resume** or **delete** any item from history
- **Fast Download** — long-press any file in a chat to download it right away
- **Ultra Fast Download** — maximum download speed for large files

### Appearance

- **20 app icons** — pick the launcher icon you like; grey is the default
- **Animated splash** — the splash screen follows the icon you selected (Android 12+)
- **Smooth Mode** — smoother scrolling and animations

### Plugins

- Optional plugin support for extra features
- **Plugins are off by default** — nothing runs until you enable it yourself, and you
  should only install plugins you trust

### Updates

- **What's New** — read the changelog of every release inside the app
- **In-app update popup** — when a newer release is published, Todegram tells you and
  lets you update without hunting for the APK

Plus the many tweaks and fixes that come with the Inugram patchset — see
[FEATURES.md](FEATURES.md) for the full list.

## Screenshots

| Todegram Settings | Ghost Mode | Download by Link |
|:---:|:---:|:---:|
| <img src="assets/screenshots/settings.png" width="240" alt="Todegram Settings"> | <img src="assets/screenshots/ghost-mode.png" width="240" alt="Ghost Mode"> | <img src="assets/screenshots/download-by-link.png" width="240" alt="Download by Link"> |
| **App Icons** | **Plugins** | **What's New** |
| <img src="assets/screenshots/app-icons.png" width="240" alt="App Icon picker"> | <img src="assets/screenshots/plugins.png" width="240" alt="Plugins"> | <img src="assets/screenshots/whats-new.png" width="240" alt="What's New update popup"> |

## Download

Get the latest build from GitHub Releases:

**[Download Todegram.apk](https://github.com/shivrajtode/Todegram/releases/latest/download/Todegram.apk)**

All versions are available on the
[Releases page](https://github.com/shivrajtode/Todegram/releases).

## Building

Todegram is a patchset applied on top of Telegram Android, not a plain fork.
The build tooling lives in `scripts/` and is driven with `pnpm`; see
[AGENTS.md](AGENTS.md) for the repository layout and build commands.

## License

Telegram Android is licensed under the **GNU General Public License v2.0**.
The Inugram patchset is licensed under the **MIT License** (see [LICENSE](LICENSE)).
Todegram keeps those notices and publishes its source here.

This is an unofficial client and is **not affiliated with Telegram**.

---

<p align="center">
  <a href="https://t.me/Shivraj_editx">
    <img src="https://t.me/i/userpic/320/Shivraj_editx.jpg" width="110" height="110" alt="@Shivraj_editx on Telegram">
  </a>
</p>

<p align="center">
  <b>Made by <a href="https://t.me/Shivraj_editx">@Shivraj_editx</a></b><br>
  If Todegram is useful to you, please give this repository a ⭐ star — it really helps!
</p>
