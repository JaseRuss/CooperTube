# CooperTube

An Android YouTube player that only plays videos and channels on a whitelist. No feeds, no recommendations.

**Status:** early prototype, made for a child's tablet. It needs Android 8.0 or newer.

## Install

1. On the device, open the [latest release](https://github.com/JaseRuss/CooperTube/releases) and download the `.apk` file.
2. Open the download. Android asks you to allow installs from the app you downloaded it with. Allow it, then tap Install.
3. Open CooperTube and set a PIN. It protects the whitelist and can't be recovered.
4. Follow the app's steps to pin it to the screen, so that leaving it needs the device's own PIN.

## What it does

- Shows the newest whitelisted videos, and every channel's older ones as you scroll back.
- Plays them in YouTube's own player, with its links, suggestions and controls blocked.
- Plays the next video by itself, five seconds after one ends.
- Goes full screen by itself once 5% of a video has played, except for Shorts.
- Lists the last 15 videos watched under Recents. That list is saved only on the device.
- Has six worlds to pick from: Space, Ocean, Dinosaurs, Bricks, Camping and Rainbow. Tap the paint palette on the home screen; no PIN is needed.
- Hides a channel from Latest videos, with a switch on the channel's own page. Its videos can still be watched there.
- Keeps favourites. Tap the heart on a video to add it to the Favourites playlist, which is saved on the device.
- Lets an adult add channels and videos by link or `@handle`, behind the PIN.
- Checks each channel for new videos once a day. One that fails is tried again at the next sync.
- Needs no YouTube account or API key.
- Updates itself from this repo's releases.

## Known limits

- YouTube gives out at most 200 videos per list without an API key. The app combines several lists for each channel, but some older videos of large channels can still be missing.
- A change at YouTube can break the player. If videos stop playing, turn "Player guard" off on the whitelist page until there is an update.
- The APK is signed with a debug key. Changing to a permanent key later means uninstalling the app first, which clears the PIN and the local list.

## The whitelist

The app combines two lists, and a video plays if either one allows it:

- the **local list**, managed in the app on the device
- the **GitHub list**, read from [`whitelist.json`](whitelist.json) in this repo

The app never writes to this repo. To add or remove something for every device, edit `whitelist.json`:

```json
{
  "channels": [{ "id": "UC...", "title": "Channel name" }],
  "videos": [{ "id": "VIDEO_ID", "title": "Video title" }]
}
```

- A channel `id` is the full channel ID starting with `UC`, not the `@handle`.
- A video `id` is the 11 characters after `watch?v=` in the video's address.
- `title` is optional and only there to make the file easier to read.

Removing an entry here does not block it on a device that also has it in its local list.

## Updates

The app checks this repo's releases when it is opened, at most every six hours, and downloads a newer version by itself. An adult has to allow installs once, under Updates on the whitelist page. After that:

- **Android 12 or newer:** the update installs by itself the next time the app is closed or the screen turns off.
- **While the app is pinned:** the update waits, because installing it would unpin the app and leave the device open.
- **Older Android:** the update waits.

When an update waits, the home screen says so, and an adult installs it from the whitelist page.

### Publish an update

1. Change `appVersion` in `app/build.gradle.kts`, for example to `0.2.1`.
2. Run `./gradlew testDebugUnitTest assembleRelease`.
3. Create a release tagged with the same version, such as `v0.2.1`, and attach `app/build/outputs/apk/release/app-release.apk`.

Every update has to be signed with the same key as the installed app, or Android refuses it. That key is `.android/debug.keystore` in the home folder of the PC that built the first release, so keep a private copy of it.

If a change at YouTube breaks the player, the place to fix it is `app/src/main/assets/player_guard.js`.

## Font

The pages a child uses are set in Fredoka, under the [SIL Open Font License](licenses/Fredoka-OFL.txt).

## Build

Needs JDK 17 and the Android SDK.

```
./gradlew assembleDebug testDebugUnitTest
```
