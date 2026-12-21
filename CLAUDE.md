# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# Refactor Goal

- use Fabirc API project when appropriate, do not create wheel

- server side config support
  - allow config through minecraft command
  - persist store config options to disk
  - do not depend on malilib
  - communicate with client mod to achieve these goal:
    - option to disable/enable client Fabric Bedrock Miner mod on server entirely (default enable)
    - allow list and block list for blocks that can/can't be breaked using client mod (and override client's config)
      - an option to control, for block not in allow/block list, block or allow them
      - by default in block mode and block breaking special blocks (listed below)
- client side GUI config interface using [MaLiLib](https://github.com/sakura-ryoko/malilib)  which provides these config options:
  - allow list and block list for blocks that can/can't be breaked using this mod
    - and an option to control, for block not in allow/block list, block or allow them
  - communicate with server, respect server's allow list and block list when play on server
  - works on server without server side install this mode
    - unconditionally add special blocks (listed below) to blocklist (and do not allow override)
      - unless server installed this mod and allow to mine these block
  - config the support block (in old mod, it is hard coded to slime block)
  - hotkey to turn on/off breaking mode.
- better bedrock breaking flow control
  - allow breaking block from all directions
  - take care of piston's quasi-connectivity
  - support [Carpet Extra](https://github.com/gnembon/fabric-carpet) accurate block placement protocol
    - when server has Carpet Extra: can place piston facing any direction without tick delay
    - on vanilla server: by default only support placing piston facing UP/DOWN (pitch takes effect immediately via `xRot`; horizontal facing requires `yHeadRot` which lags by one tick — see `doc/related minecraft quirk.md`)
- [Mod Menu](https://github.com/TerraformersMC/ModMenu) integration
- English only; user-facing strings are written inline (no lang files)

Special blocks:

- barrier
- all variant of command block
- structure block
- structure void
- jigsaw block

## Known Minecraft Quirks

See `doc/related minecraft quirk.md` for detailed write-ups. Key quirk affecting design:

- **yHeadRot update delay**: `Direction.orderedByNearest` uses `getViewYRot()` which reads `yHeadRot`, updated only in `LivingEntity#aiStep`. When sending `ServerboundMovePlayerPacket.Rot` to fake player look direction for piston placement, the yaw change does NOT take effect until the player entity ticks once on the server. Pitch changes (via `xRot`) are immediate. This limits vanilla-server piston placement to UP/DOWN only, unless a one-tick delay or Carpet Extra protocol is used.

## Build & Development

Single-version project targeting **Minecraft 26.3** with plain Fabric Loom (unobfuscated, no mappings). Requires JDK 25+ and Gradle 9.9+ (wrapper included).

```console
$ ./gradlew build        # JAR in build/libs/
$ ./gradlew runClient
$ ./gradlew runServer
```

All dependency versions live in `gradle.properties`. MaLiLib artifacts are named `malilib-fabric-<mc version>` on https://masa.dy.fi/maven/sakura-ryoko.

MaLiLib is client-only (`"environment": "client"`), so it is listed under `recommends` in `fabric.mod.json` (a hard `depends` would stop dedicated servers from starting); `BedrockMinerClient` checks for it at startup instead.

## Architecture

This is a **Minecraft Fabric mod** that automates breaking bedrock blocks via piston/redstone-torch mechanics. 

### Source sets

Loom uses split environment source sets (`loom.splitEnvironmentSourceSets()`):

| Source set | Purpose |
|---|---|
| `src/main/` | Shared code (client + server) |
| `src/client/` | Client-only code |

Both source sets contain Kotlin and Java code — Kotlin is the primary language, Java is used for Mixin classes only.

### Entrypoints (`fabric.mod.json`)

- `BedrockMiner` (`ModInitializer`): registers the config-sync payload on both sides
- `BedrockMinerServer` (`DedicatedServerModInitializer`): server config + `/bedrock-miner` commands
- `client.BedrockMinerClient` (`ClientModInitializer`): client events, MaLiLib config, renderer

### Mixins

Only `src/client/resources/bedrock-miner.client.mixins.json` (`ServerboundMovePlayerPacketMixin`, forces the rotation in movement packets for Vanilla All Directions mode). Mixins are written in Java.

### Breaking flow

- `BreakingFlowController`: attack callback, block allow/deny checks, coroutine scope
- `BreakingFlow`: per-block coroutine (place piston + torch, wait for extension, one-tick swap, verify, clean up)
- `Approach`: picks piston/torch/support positions; placement depends on `ApproachMode`
- `ClientTickScheduler`: resumes coroutines on client ticks

### Dependencies

- `fabric-loader` — mod loader
- `fabric-api` — Fabric API bundle
- `fabric-language-kotlin` — Kotlin stdlib and language adapter for Fabric

## CI

GitHub Actions (`.github/workflows/build.yml`) builds on every push and PR with Temurin JDK 25. Artifacts are uploaded from `build/libs/*.jar`.
