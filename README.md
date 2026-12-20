# Daily Meme

Every day at a chosen time, a notification shows a random meme from a folder.
Tap it and WhatsApp opens in your friend's chat with the meme attached. Just press send.

## Install
1. Download `DailyMeme.apk` from the [latest release](https://github.com/mertyuks3l/daily-meme/releases/latest) on the phone.
2. Open it and allow "Install unknown apps" for your browser or file manager.

## Set up (in the app)
1. **Choose folder**: pick the meme folder (e.g. `Pictures/Memes`). Android doesn't allow
   picking the root of Download or internal storage, so the memes must be in a subfolder.
2. **Number**: the friend's WhatsApp number with country code, e.g. `+90 555 123 45 67`.
3. **Time**: pick the time and turn on *Daily notification*.
4. Allow notifications. If the app shows *Allow exact time*, tap it so the reminder comes on time.
5. Test with **Show today's notification now**.

## How it works
- Notification buttons: **Send** opens WhatsApp; **Another one** swaps in a different meme.
- A meme counts as sent when you tap Send, and won't be picked again. "Reset sent history" clears that.
- Pictures, GIFs and videos in the folder and all its subfolders are used (hidden folders like `.thumbnails` are skipped).
- On Xiaomi/Huawei/Samsung phones, if the notification stops coming, set the app's battery
  usage to "Unrestricted" / allow autostart.

## Build
Needs the Android SDK (path in `local.properties`).

- Debug: `./gradlew assembleDebug`
- Release: `./gradlew assembleRelease`. It is signed with the key named in `keystore.properties`
  (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), which is not in the repo.
  Without that file the release APK comes out unsigned.

Icons are from Google's Material Icons (Apache License 2.0).
