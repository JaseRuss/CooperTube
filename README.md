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
- Lets an adult add channels and videos by link or `@handle`, behind the PIN.
- Needs no YouTube account or API key.

## Known limits

- YouTube gives out at most 200 videos per list without an API key. The app combines several lists for each channel, but some older videos of large channels can still be missing.
- YouTube can show ads. Taps on its player are blocked, so ads can't be skipped.
- At the start of a video, YouTube briefly shows its own buttons. They don't react to taps.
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

## Build

Needs JDK 17 and the Android SDK.

```
./gradlew assembleDebug testDebugUnitTest
```
