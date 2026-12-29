# Whitelist Tube

An Android YouTube player that only plays videos and channels on a whitelist. No feeds, no recommendations.

**Status:** not built yet. This repo currently holds the shared whitelist.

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
