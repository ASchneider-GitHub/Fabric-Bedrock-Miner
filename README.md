# Fabric-Bedrock-Miner
A Fabric mod for Minecraft **26.3** that "mines" bedrock (and other unbreakable blocks) using piston retraction.

> **This is a modified version** of [Fabric-Bedrock-Miner](https://github.com/LXYan2333/Fabric-Bedrock-Miner) by LXYan2333, based on commit `a0dcb62`
> and changed in December 2026. It has bug fixes and updated code, and supports only Minecraft 26.3. It is not an official release, so please don't report its problems to the original author.
> Like the original, it is licensed under the GPL; see [LICENSE](LICENSE).

# Showcase
https://www.youtube.com/watch?v=b8Y86yxjr_Y

# Requirements

Client:
- Fabric API https://modrinth.com/mod/fabric-api
- Fabric Language Kotlin https://modrinth.com/mod/fabric-language-kotlin
- MaLiLib https://modrinth.com/mod/malilib
- (Optional) Mod Menu https://modrinth.com/mod/modmenu

Server (optional): Fabric API and Fabric Language Kotlin. MaLiLib isn't needed on servers.

# Usage
Have these ready:
1. An Efficiency V diamond (or netherite) pickaxe
2. Haste II (beacon)
3. Pistons (at least 2)
4. Redstone torches
5. Slime blocks (or whatever support block you set in the config)

Open the config menu with `LEFT_ALT+B+C`, and turn the mod on or off with `LEFT_ALT+B+M`. Both hotkeys can be changed.

While the mod is on, left-click bedrock to break it.

## Server config
With the mod installed on a server, operators can limit which blocks clients may break:

```
/bedrock-miner blocklist|allowlist add|remove|clear|list [block]
/bedrock-miner mode BLOCKED|ALLOWED    # what to do with blocks in neither list
/bedrock-miner show
/bedrock-miner reload
```

The settings are saved to `config/bedrock-miner-server.json`. On servers without the mod, clients never break barriers, command blocks, structure blocks, structure voids or jigsaw blocks.

# Building
Requires JDK 25 or newer.

```console
$ ./gradlew build
```

The JAR is written to `build/libs/`.
