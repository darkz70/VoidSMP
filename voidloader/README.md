# VoidLoader — Fabric 26.4

VoidLoader is a **client-side Fabric mod**, not a Paper plugin. It delivers a
server content pack over the network when a player joins an allowed server.
The delivered bytes are kept **in memory only**: VoidLoader does not write the
zip, unpack it into `resourcepacks/`, or create a content cache on the player's
disk. The pack is removed when the player disconnects.

The loader itself contains no game content and no mod code. The downloadable
content is a resource pack (textures, models, sounds, languages, etc.), not a
client mod JAR. A client cannot receive new Java mod code through this mod.

## Safety model

- `allowedServers` is empty by default, so nothing is downloaded anywhere until
  it is configured.
- Singleplayer/local worlds and servers outside the allowlist do not load the
  content.
- A new connection clears the previous session's pack before checking the new
  server.
- Disconnecting clears the pack and reloads client resources.
- The manifest must contain the SHA-1 of the zip. The client verifies it before
  using the content, and limits archive sizes and entry paths.

This is session isolation, not a claim that a determined user can never copy
bytes from memory or network traffic. There is no persistent player-owned mod
file for them to install and test in another world.

## Build

Requirements: JDK 25 and Gradle 9.9.2 (the repository CI uses both).

```bash
cd voidloader
gradle build
```

Outputs:

- `build/libs/VoidLoader-Fabric-1.0.0.jar` — the client mod;
- `build/distributables/voidloader-content-1.0.0.zip` — an example content pack
  for hosting on the server side.

The zip is for the server/hosting side. Players do not need to download or
install it manually.

## Host the content

1. Put the real pack in `content/` (`pack.mcmeta` plus `assets/`), then run
   `gradle packageContent` or `gradle build`.
2. Host the resulting zip at a direct HTTPS URL.
3. Create a manifest next to it:

   ```json
   {
     "version": "1.0.0",
     "url": "https://example.com/voidloader-content-1.0.0.zip",
     "sha1": "<40-character SHA-1 of the zip>"
   }
   ```

   `sha1` is required. See `content/manifest.example.json` for the shape (its
   zero hash is only a placeholder).
4. On each player client, edit `config/voidloader.json`:

   ```json
   {
     "enabled": true,
     "allowedServers": ["mc.example.net"],
     "manifestUrl": "https://example.com/voidloader-manifest.json",
     "verbose": true
   }
   ```

The allowlist contains hosts, not ports. Ports, case, IPv6 brackets, and a
trailing dot are normalized for comparison.

## Configuration

| Field | Meaning |
| --- | --- |
| `enabled` | Enables or disables the loader. |
| `allowedServers` | Allowlist of multiplayer server hosts. Empty means nowhere. |
| `manifestUrl` | URL of the JSON manifest. Required for delivery. |
| `verbose` | Enables informational messages in the client log. |

## Implementation notes

- Minecraft **26.4**, Fabric Loader **0.20.1**, Fabric API **0.169.4+26.4**,
  Loom **1.19.7**, JDK **25**.
- `ClientPlayConnectionEvents.JOIN` / `DISCONNECT` delimit a session.
- A small client `PackRepository` mixin installs one dynamic repository source.
  The source exposes a pack only while `ContentPackSource` has an active pack.
- `ContentPackResources` implements the vanilla 26.4 `PackResources` API over
  byte arrays. `ContentPackApplier` uses the 26.4 `reloadResourcePacks()` method.
- The example `pack.mcmeta` uses the 26.x `min_format` / `max_format` fields.

## Current limitation

This delivers **resources**, not server-side Java mods or datapacks. New blocks,
items, or behavior that require client code still need an appropriate client
mod; that code is deliberately not delivered by VoidLoader.
