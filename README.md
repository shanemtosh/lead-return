<p align="center"><img src="docs/icon.png" width="100" alt="A golden rope with a green return arrow"></p>
<h1 align="center">Lead Return</h1>
<p align="center">Let go of a lead or walk too far, and it goes straight back into your inventory.</p>
<p align="center"><a href="https://github.com/shanemtosh/lead-return/releases/latest"><strong>Download the server mod</strong></a> · <a href="#installation">Installation</a> · <a href="https://github.com/shanemtosh/lead-return/issues">Report a problem</a></p>

![Server test results for one release or snap. Vanilla: one lead on the ground. Lead Return: one lead in the holder's inventory instead.](docs/before-after.png)

Lead Return changes **where the lead goes**, not how far it stretches. Your animals can still fall behind and the leash can still snap. You just don't have to retrace your steps to find the item.

## Installation

**Minecraft Java 26.4 only** · Dedicated Fabric server · Tested with Fabric Loader 0.20.1 and Java 25

1. Download `lead-return-1.0.0+26.4.jar` from [Releases](https://github.com/shanemtosh/lead-return/releases/latest). Skip the source archives.
2. Stop the server and place the JAR in its `mods/` folder.
3. Restart the server. Players don't install anything. No separate Fabric API or configuration is needed.

To uninstall, stop the server, remove the JAR and restart. There are no custom items or saved ownership records.

## What happens in multiplayer?

- **A player lets go or the lead snaps:** the current holder gets one lead. It can stack with other leads.
- **Someone else cuts the lead:** it goes to the holder, not the person cutting it or a nearby player.
- **No room left:** the lead drops where it normally would.
- **Fence knots, mob-to-mob leads or inactive holders:** vanilla behavior applies. Creative and spectator behavior is unchanged.
- **A transfer or another action that normally drops nothing:** no extra lead is created.

The mod only intercepts a vanilla leash drop. It doesn't collect existing items. Mods that replace the same drop logic may conflict.

## Build and test

Use Bash, JDK 25, Python 3 and curl on Linux. `fetch.py` downloads the [official server](https://piston-meta.mojang.com/v1/packages/3a6156214e8e872d28b5b9e8a0ec6d668db7508c/26.4.json) and [Fabric dependencies](https://meta.fabricmc.net/v2/versions/loader/26.4/0.20.1/server/json) and verifies SHA-256 hashes. No game binaries are bundled.

```sh
bash build.sh        # Build the server JAR in dist/
bash verify.sh       # Run both comparisons and verify the release checksum
```

The [test runner](test/Checks.java) uses a real Minecraft test world with simulated player connections. Without the mod, both manual release and a distance snap leave a lead on the ground. With it, the same actions return one lead to the holder and leave none on the ground. The suite also checks transfers, duplicate detachments, inventory limits and fallback behavior. These are isolated server tests, not recordings of client gameplay.

[GitHub Actions](https://github.com/shanemtosh/lead-return/actions) builds and tests changes. Version tags publish the verified JAR and `SHA256SUMS`. The reference build uses OpenJDK 25.0.2 on Linux x64.

## License

[MIT](LICENSE). An independent mod, not affiliated with or endorsed by Mojang or Microsoft.
