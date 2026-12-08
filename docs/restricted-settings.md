# Notification access after a browser install

Recorded on 8 Dec 2026. This is the first piece of evidence the idea review asked for: the release
APK installed the way a judge would install it from a link, and what Android then does with the
notification-access toggle.

## Setup

| | |
|---|---|
| Device | Android 15 (API 35) emulator, Google APIs image, Pixel 7 profile |
| Build | `assembleRelease`, minified with R8, version 1.0 |
| Signing | Local debug key. The permanent dApp Store keystore does not exist yet |
| Install route | APK served over HTTP from the host, opened in Chrome 124 on the device |
| What Android recorded | installer `com.google.android.packageinstaller`, originating package `com.android.chrome`, `packageSource=4` (downloaded file) |

`adb install` was not used, because it is exempt from the restriction and would have proved nothing.

## Result

- A browser install on Android 15 cannot be given notification access straight away. The toggle is
  greyed out and tapping it shows "App was denied access".
- "Simulate a payment" works regardless. With access off the screen shows **51¢ for Alphabet**,
  "Path: straight to the parser". With access on it shows **51¢ for Alphabet**, "Path: notification
  listener".
- Unlocking access takes five stages and twelve taps. They are listed below.
- Wallet sign-in and message signing work on the same minified build with the Fake Wallet
  (`docs/step-1/`).

## Installing from the browser

| # | Screen | Tap |
|---|---|---|
| 1 | Chrome: "File might be harmful. Do you want to download crumbs.apk anyway?" ([01](restricted-settings/01-chrome-file-might-be-harmful.png)) | Download anyway |
| 2 | Chrome: "File downloaded" ([02](restricted-settings/02-chrome-file-downloaded.png)) | Open |
| 3 | "For your security, your phone currently isn't allowed to install unknown apps from this source." ([03](restricted-settings/03-install-unknown-apps-blocked.png)) | Settings |
| 4 | Install unknown apps, Chrome ([04](restricted-settings/04-allow-chrome-to-install.png)) | Allow from this source. The installer comes back by itself |
| 5 | "Do you want to install this app?" ([05](restricted-settings/05-installer-do-you-want-to-install.png)) | Install |
| 6 | "App installed." ([06](restricted-settings/06-installer-app-installed.png)) | Open |

Steps 3 and 4 appear once per browser, not once per app.

## The fallback, before any permission

| # | Screen | Tap |
|---|---|---|
| 7 | Crumbs, notification access "Off". Android asks "Allow Crumbs to send you notifications?" on the first press, which is an ordinary permission and not a restricted one | Simulate a payment, then Allow |
| 8 | "51¢ for Alphabet. Path: straight to the parser. Notification access is off. The notification was still posted, and the same text went straight to the parser." ([07](restricted-settings/07-simulate-with-access-off.png)) | |
| 9 | The notification really is in the shade: "Google Play, $7.49 with Visa ••4242" ([08](restricted-settings/08-the-posted-notification.png)) | |

## Unlocking notification access

| Stage | Screen | Tap |
|---|---|---|
| 1. Try the toggle | Crumbs opens its own row in Settings. "Allow notification access" is greyed out and reads "Controlled by Restricted Setting" ([09](restricted-settings/09-notification-access-greyed-out.png)) | Notification access (in Crumbs), then the greyed toggle |
| 2. Get blocked | "App was denied access. Access to this permission can put your personal and financial info at risk. It's possible the app won't work properly without this restricted permission. Learn how to allow access" ([10](restricted-settings/10-restricted-setting-dialog.png)) | OK, then Back |
| 3. Allow restricted settings | App info now has a three-dot menu holding one item, "Allow restricted settings" ([11](restricted-settings/11-app-info.png), [12](restricted-settings/12-overflow-allow-restricted-settings.png)). A toast confirms "Restricted settings allowed for Crumbs" ([13](restricted-settings/13-after-allowing-restricted-settings.png)) | App info (in Crumbs), the three dots, Allow restricted settings, then Back |
| 4. Turn it on | The toggle is live ([14](restricted-settings/14-notification-access-unlocked.png)). Android asks "Allow notification access for Crumbs?" ([15](restricted-settings/15-allow-notification-access-dialog.png)) and the toggle turns on ([16](restricted-settings/16-notification-access-on.png)) | Notification access (in Crumbs), the toggle, Allow, then Back |
| 5. Hear a payment | Crumbs reads "On, listening for payments". "51¢ for Alphabet. Path: notification listener" ([17](restricted-settings/17-simulate-with-access-on.png)) | Simulate a payment |

## What this settles

- **The menu really is hidden until the toggle has been tried.** On a fresh browser install, App info
  has no three-dot menu at all ([11a](restricted-settings/11a-app-info-before-any-attempt.png)). The
  app-op `ACCESS_RESTRICTED_SETTINGS` reads `default` after install, `ignore` after the blocked tap
  and `allow` after the menu item. The guided screen has to send the user to the toggle first.
- **Android 15's wording differs from the Android 13 and 14 write-ups.** There is no "Restricted
  setting" dialog title. The row says "Controlled by Restricted Setting" and the dialog says "App was
  denied access". The guided screen should quote these words.
- **Android 15 added no extra confirmation dialog** beyond the two above, on this image.
- **Both settings pages can be opened directly.** `ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS`
  lands on the Crumbs toggle and `ACTION_APPLICATION_DETAILS_SETTINGS` on App info. Opened without a
  new-task flag, Back returns to Crumbs each time. Nothing opens "Allow restricted settings" itself.
- **Chrome adds three screens of its own** before the installer appears.

## Not checked here

- A real Seeker. The screens above are from the stock Android 15 emulator image.
- A phone with a screen lock. The emulator has none, so no PIN or fingerprint prompt appeared after
  "Allow restricted settings". A locked phone is expected to ask for one.
- An install from the dApp Store, which should skip the unlock stages entirely.
