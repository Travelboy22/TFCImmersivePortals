# TFC Immersive Portals: changes from upstream

A fork of [Immersive Portals for NeoForge](https://github.com/iPortalTeam/ImmersivePortalsModForNeo) 6.0.7
(tag `v6.0.7`, commit `aede93a4`) by qouteall, Nick1st and the iPortalTeam contributors, under the
Apache License 2.0. Fork by Travelboy22 for the TerraFormaRoma modpack. Not an official release: report
problems with this fork to Travelboy22, not to the Immersive Portals team.

## 6.0.7-tfc.3 (in progress)
- Crash fix with AsyncParticles: near a portal, `ClientWorldLoader.tickRemoteWorldRandomTicksClient`
  ticked the whole ParticleEngine a second time for the other world. That raced with AsyncParticles'
  worker threads and crashed with "particle is null" in AsyncTickBehavior.shouldRemove. When
  AsyncParticles is loaded the extra tick is skipped; AsyncParticles already ticks every particle.

## 6.0.7-tfc.2
- The first-start screen's icon showed as a magenta/black square (upstream bug: it loads
  `immersive_portals:icon.png`, but the icon was only at the jar root). The icon is now also at
  `assets/immersive_portals/icon.png`.

## 6.0.7-tfc.1
- New mod ids so it can't be mistaken for upstream: `tfcimmersiveportals`, `tfcimmersiveportals_util`,
  `tfcimmersiveportals_extras` (upstream: `immersive_portals_core`, `q_misc_util`, `imm_ptl`).
  Display name "TFC Immersive Portals". Java packages (`qouteall.*`) and the `immersive_portals`
  registry/asset namespace are unchanged, because Distant Horizons finds Immersive Portals by its
  class names and turns off the features that clash with it.
- Sodium 0.8.13 port:
  - `MixinSodiumOcclusionCuller`: `OcclusionCuller.Visitor` became `RenderSectionVisitor` (this was the
    world-load crash). `processQueue` now also reads the camera section, so it gets the portal's start
    section too.
  - `MixinSodiumViewport`: `isBoxVisible` now calls `Frustum.testSection(x, y, z)` instead of `testAab`.
- AsyncParticles: `MixinClientLevel_Sound` skips the cross-portal sound lookup off the render thread.
  AsyncParticles plays animateTick sounds on worker threads, where the nearby portal search is not
  allowed, and it disabled its async animation tick with an error.
- Build compiles against the pack's Sodium 0.8.13 and Iris 1.8.14-beta.1 jars (put them in `deps/`, not
  committed). Removed upstream's dev-only test mods (Pehkui, Aether, Oritech, Create, Mekanism) from the
  build; no source used them.
- LICENSE and NOTICE are shipped in the jar (`META-INF/`).

Files changed by this fork start with a "Modified by Travelboy22" comment.

## Known, left as upstream
- AsyncParticles cancels `MixinParticleEngine.onTickParticle` on purpose (it ticks particles itself).
- "Shader particle could not find uniform named iportal_ClippingEquation": a mod in the pack replaces the
  vanilla particle shader, so particles are not clipped at the portal plane. Cosmetic.
- Distant Horizons 3.4.1 turns some of its own features off while Immersive Portals is loaded (by design).
- Upstream's mod info checker still shows its compatibility chat warnings (Create, Entity Culling,
  Simple Voice Chat, Vivecraft) once per world join.
