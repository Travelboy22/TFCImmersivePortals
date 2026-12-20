# TFC Immersive Portals (Unofficial Fork)

An unofficial fork of [Immersive Portals for NeoForge](https://github.com/iPortalTeam/ImmersivePortalsModForNeo) 6.0.7
by qouteall, Nick1st and the iPortalTeam contributors. Made by Travelboy22 for the Terraforma Roma modpack: NeoForge
1.21.1 with TerraFirmaCraft, Sodium 0.8, Iris and Distant Horizons. Apache License 2.0, like the original.

- This is not an official Immersive Portals release. Report problems with this fork here, not to the Immersive
  Portals team.
- What the fork changes, version by version: [CHANGES-TFC.md](CHANGES-TFC.md). Credits: [NOTICE](NOTICE).
- Mod ids: `tfcimmersiveportals`, `tfcimmersiveportals_util`, `tfcimmersiveportals_extras`. The Java packages are the
  original's, so do not install it next to the original mod.
- Files changed by the fork start with a "Modified by Travelboy22" comment.
- Building: the build compiles against two jars that are not in the repository. Put them into `deps/`:
  `net.caffeinemc.sodium-neoforge-0.8.13+mc1.21.1-mod.jar` (found inside the Sodium 0.8.13 NeoForge jar under
  `META-INF/jarjar/`) and `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`. Then run `./gradlew build`.

The original README of Immersive Portals follows, unchanged.

---

# Immersive Portals Mod

It's a Minecraft mod that provides see-through portals and seamless teleportation. It also can create "Non-Euclidean" (Uneuclidean) space effect.

![immptl.png](https://i.loli.net/2021/09/30/chHMG45dsnZNqep.png)

[On CurseForge](https://www.curseforge.com/minecraft/mc-mods/immersive-portals-mod)     [On Modrinth](https://modrinth.com/mod/immersiveportals)     [Website](https://qouteall.fun/immptl/)

This mod changes a lot of underlying Minecraft mechanics. This mod allows the client to load multiple dimensions at the same time and synchronize remote world information(blocks/entities) to client. It can render portal-in-portals. The portal rendering is roughly compatible with some versions of Sodium and Iris. The portal can transform player scale and gravity direction.  [Implementation Details](https://qouteall.fun/immptl/wiki/Implementation-Details)

(This is the Fabric version of Immersive Portals. [The Forge version](https://github.com/iPortalTeam/ImmersivePortalsModForNeo))

## API

This mod also provides some API for:

* Manage see-through portals
* Dynamically add dimensions
* Synchronize remote chunks to client
* Render the world into GUI
* Other utilities

[API description](https://qouteall.fun/immptl/wiki/API-for-Other-Mods.html).

## How to run this code
https://fabricmc.net/wiki/tutorial:setup

## Other

[Wiki](https://qouteall.fun/immptl/wiki/)

[Discord Server](https://discord.gg/BZxgURK)

[Support qouteall on Patreon](https://www.patreon.com/qouteall)

