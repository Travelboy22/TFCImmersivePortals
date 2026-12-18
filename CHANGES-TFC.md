# TFC Immersive Portals: changes from upstream

A fork of [Immersive Portals for NeoForge](https://github.com/iPortalTeam/ImmersivePortalsModForNeo) 6.0.7
(tag `v6.0.7`, commit `aede93a4`) by qouteall, Nick1st and the iPortalTeam contributors, under the
Apache License 2.0. Fork by Travelboy22 for the TerraFormaRoma modpack. Not an official release: report
problems with this fork to Travelboy22, not to the Immersive Portals team.

## 6.0.7-tfc.5
Getting along with Porta Amicorum, a mod that builds on this one and shows a friend's world, from
another server, through a gate. Nothing changes for portals between the worlds of one server.
- Light of far terrain: the hook that tfc.4 put on Distant Horizons' light copy sat at the same
  place as one of Porta Amicorum's, which takes the light of a gate view for the far terrain it
  draws inside that view. Two hooks at the same place run in the order they are put in. This
  mod's was put in first and throws the copy away, so the other never saw it. Seen in Porta
  Amicorum's two-game test with tfc.4: the line "Distant Horizons keeps the light of the player's
  world while a portal view is drawn" was written in both games, which can only happen when this
  mod's hook runs first. `MixinDistantHorizonsRenderWrapper` is now put in last (mixin priority
  2000 and injector order 2000 against the usual 1000), so a hook of another mod sees the light
  before this one drops it.
- Rain behind a portal: tfc.4 asked "does it rain there" in the client tick. The answer depends
  on TerraFirmaCraft's calendar, and Porta Amicorum puts the friend's calendar in place only for
  as long as the gate view is drawn. In the same test the first answer was taken 9 seconds before
  the friend's calendar had arrived, and every later one with the player's own calendar.
  `IPTfcClientCompat` now asks while the view is drawn, once per client tick, and the tick only
  moves the kept value towards the last answer. For the worlds of one server, which share one
  calendar, this gives the same values as before.
- The kept rain values are filed under the world object, no longer under its dimension key. Porta
  Amicorum gives a world another key when the player walks through a gate, and with the key the
  rain shown in the view was lost at the step.

Checked in the test clone, once with Porta Amicorum's jar loaded and once without:
- The game's own transformed classes (Mixin's class export). With both mods, Porta Amicorum's hook
  comes before this mod's in `MinecraftRenderWrapper_neoforge.updateLightmap`, and the "keeps the
  light" line is not written. Without Porta Amicorum only this mod's hook is there and the line is
  written at the first portal view.
- Both mods hook the same `Player.blockPosition()` call in TerraFirmaCraft's
  `ClientSolarCalculatorBridge.getDayTime`, Porta Amicorum with a redirect and this mod with a
  wrapper. In the transformed class the wrapper calls the redirect, so both are in effect.
- Through the Nether portal, in both runs: rain and night show in the overworld view, the Nether
  view shows none, and the first frame after stepping into the rainy overworld has full rain.
- Not checked here: a gate view of another server's world, which needs two games. That is Porta
  Amicorum's own test.

## 6.0.7-tfc.4
Wrong pictures behind a portal:
- Day and night: TerraFirmaCraft works the time of day out by the sun, and the hours of the sun
  depend on the latitude, which is the z coordinate of the place the player stands. For a world
  seen through a portal it took the player's z in the player's own world. Nether coordinates are
  an eighth of the overworld's, so from the Nether the overworld always got the sun of a place far
  away. At the test portal (overworld z 14779, Nether z 1841) the view showed bright day at 18:00
  while it was dusk on the other side, and the light jumped when the player stepped through.
  `MixinTfcClientSolarCalculatorBridge` takes the place the view looks from instead.
- Rain: TerraFirmaCraft keeps one rain value on the client, for the place the player stands, and
  every world on the client is drawn with it. The overworld seen from the Nether never showed
  rain, and after stepping into a rainy overworld the rain faded in over 5 seconds. The Nether
  seen from a rainy overworld was drawn with the overworld's rain. `IPTfcClientCompat` keeps a
  rain value for every world that is drawn through a portal, worked out by TerraFirmaCraft's own
  rule for the place the view looks from, and `MixinTfcClimateRenderCache` answers with it while
  that world is drawn or ticked. After a crossing the kept value carries on for up to 110 ticks,
  until TerraFirmaCraft's own value has caught up. Measured at the crossing into a rainy
  overworld: full rain from the first frame, where TerraFirmaCraft's own value starts at zero and
  needs 100 ticks. At the crossing into the Nether: no rain from the first frame.
- Light of far terrain: Distant Horizons copies the light texture each time any light texture is
  brought up to date and files the copy under the player's world. This mod has one light texture
  per world and brings another world's texture up to date while it draws that world's portal view,
  so the player's world held the other world's light until the next frame started.
  `MixinDistantHorizonsRenderWrapper` leaves the copy out while a portal view is drawn. Found by
  the Porta Amicorum session.

Leaving a world:
- A packet for another world that was queued just before its connection closed was still handled
  after the client's worlds had been cleaned up. `PacketRedirectionClient.handleRedirectedPacket`
  now makes the check the game makes for every other packet (`shouldHandleMessage`) and drops it.

Checked, no change needed:
- The pale blue squares that show on screen in the rain, and for about 5 seconds after stepping
  from a rainy overworld into the Nether, are Cold Sweat's "wet" droplets. They are drawn on the
  screen, not in the world, and stay in place when the camera turns. `"Show Water Effect"` in
  `config/coldsweat/client.toml` turns them off (0), keeps only the dripping particles (1) or only
  the droplets (2).
- The log line "Reset the client stable timer because the target time is too far behind" at a
  crossing is upstream's and harmless.
- The log line "Chunk loading failure" from `ImmPtlChunkTickets` is upstream's. It is written when
  a chunk's loading state is asked for before the game has brought it up to date, which happens
  after a slow server tick. The chunk still loads.
- Upstream's chat warnings, its internet lookup and its first-start screen can be switched off in
  `config/immersive_portals.json`: `"enableWarning": false`, `"checkModInfoFromInternet": false`,
  `"enableUpdateNotification": false`, `"initialScreenShown": true`.

## 6.0.7-tfc.3
Crashes and wrong pictures:
- Crash fix with AsyncParticles: near a portal, `ClientWorldLoader.tickRemoteWorldRandomTicksClient`
  ticked the whole ParticleEngine a second time for the other world. That raced with AsyncParticles'
  worker threads and crashed with "particle is null" in AsyncTickBehavior.shouldRemove. When
  AsyncParticles is loaded the extra tick is skipped; AsyncParticles already ticks every particle.
- Black world around a portal in the dark (night, caves, the Nether): More Darkness runs a
  full-screen "dark sight" pass at the end of `GameRenderer.renderLevel`. This mod calls that
  method again for every portal view, so the pass ran in the middle of the frame, cleared the
  screen and put the picture back only inside the portal. `MixinMoreDarknessPerceptionEffects`
  skips the pass inside portal views; More Darkness still runs it once per frame. `MixinPostChain`
  is the general guard for the same mistake in any mod: a post effect that writes to the screen
  target is skipped while a portal view is drawn.
- Wrong plant colours behind a portal (olive or white leaves that stayed wrong after walking
  through): TerraFirmaCraft keeps its climate per world on the client and was written for a client
  that holds one world. Three fixes, see `IPTfcCompat`:
  - the server now sends a world's climate model to every player who gets to see that world, not
    only to players standing in it;
  - chunk packets, and NeoForge's chunk watch and unwatch events, now run while packets are
    addressed to the chunk's world (`PlayerChunkLoading`, `ImmPtlChunkTracking`), so data that
    mods send from those events reaches the right world on the client. This helps every mod that
    sends per-chunk data, not only TerraFirmaCraft;
  - while a chunk is built, TerraFirmaCraft's "the client's world" answers with the world the chunk
    is in (`ChunkBuildLevel`, `MixinSodiumChunkJobTyped`, `MixinTfcClientHelpers`,
    `MixinTfcClimateRenderCache`).
- Modded entities missing behind a portal: NeoForge handles two of its own packets in the world
  the player stands in: the extra spawn data of entities with `IEntityWithComplexSpawn`, and synced
  data attachments. For another world that lookup found nothing and the data was dropped silently.
  `MixinNeoForgeClientPayloadHandler` makes both use the world the packet is for. If a mod's
  spawn data cannot be read for an entity of another world, that is logged and the player stays
  connected (NeoForge would disconnect them). Seen in the pack with a Create train carriage: it
  was missing when the game was started in the Nether and the player walked back to the overworld.

Stalls:
- Walking through a portal froze the picture for 150 to 370 ms. TFC Volcanoes searched the ore
  texture folder of every resource pack and mod each time a mineral sheet face was first drawn.
  `MixinTfcVolcanoesClientHelpers` reads the folder once and answers later searches from memory
  (emptied on resource reload). Measured after the fix: slowest frame 48 ms.

Working with the pack's other mods:
- Other mods look for Immersive Portals by its original mod ids, so the new ids of tfc.1 had switched
  their Immersive Portals support off. The ids stay; the fork now does the work itself:
  - Distant Horizons: `IPDistantHorizonsCompat` puts this fork's id into Distant Horizons' list of
    Immersive Portals ids before it reads the list. Distant Horizons then stops drawing far terrain
    inside portal views, keeps the vanilla fog there, and takes the player's position and world from
    the start of the frame.
  - AsyncParticles: no particles are drawn inside portal views (`MixinParticleEngine`), its GPU
    particles are limited to the player's world (`MixinAsyncParticlesParticleRenderer`), and its
    block animation ticks stay on the main thread (`MixinAsyncParticlesConfigHelper`). These are
    the same three things AsyncParticles does when it finds Immersive Portals.
- Distant Horizons' chat warning "Immersive Portals Mixin Fail" was a false alarm. Distant Horizons
  checks that its hook into `RenderStates.updatePreRenderInfo` ran in the last 5 seconds. The hook
  runs at the start of every frame and the check later in the same frame, so one frame longer than
  5 seconds (a shader pack being compiled) raised the warning. `MixinDistantHorizonsPortalAccessor`
  keeps the warning for a hook that has never run.
- Immersive Optimization made everything behind a portal move in slow motion. It ticks an entity
  less often the farther it is from the nearest player of its own world, and a world without
  players gets the slowest rate for everything: one tick in twenty. Measured in the pack: an item
  behind the portal aged 19 ticks while one next to the player aged 375. Falling blocks hung in
  the air and animals crawled. `IPImmersiveOptimizationCompat` keeps, for every player, the place
  their position maps to through each portal they can see through, and
  `MixinImmersiveOptimizationTickScheduler` lets Immersive Optimization count those places as
  players when it measures the distance. Its own rules then apply unchanged. Measured after the
  fix: 337 ticks against 335.
- Immersive Optimization's "is it on screen" test (singleplayer only) kept the first world renderer
  it saw. This mod has one world renderer per world, so after the first portal crossing the test
  asked the world the player had left and everything in the new world counted as off screen.
  `IPImmersiveOptimizationClientCompat` gives it an answer that follows the player: the view of
  the player's own world as set up at the start of the frame. Entities of other worlds count as
  on screen.
- The same test ran on Immersive Optimization's own thread while the render thread was still
  setting a view up, and now and then hit a frustum without a portal culler: a
  NullPointerException in its log every few minutes. `MixinFrustum` treats such a frustum as
  "cannot tell", which is what the vanilla test then decides.
- A player who walks through a portal now raises NeoForge's `PlayerChangedDimensionEvent`
  (`O_O.onPlayerTravelOnServer`). The NeoForge port had left this empty, so other mods never
  learned that the player had changed worlds. Packets that listeners send are addressed to the
  new world.
- BadOptimizations: `neoforge.mods.toml` marks `enable_lightmap_caching` and
  `enable_sky_color_caching` as incompatible. Both caches share one "did this tick change" flag
  between all worlds, so the world behind a portal never got its light texture or sky colour
  updated.
- Sodium: the normal view keeps Sodium's own cave culling (`MixinSodiumOcclusionCuller`). Upstream
  used its portal rule for every view, and that rule answers "off" when no portal is being drawn,
  so cave culling was off everywhere while the mod was installed.
- `MixinParticleEngine`: upstream's "skip particles when more than 4 portals are drawn" check did
  not fit the render method NeoForge calls and never ran. It fits both render methods now.

Test aids. All are off unless the game is started with `-Dtfcip.crossingRecorder=<folder>`:
- `CrossingRecorder` saves small pictures and timings of the frames around each portal crossing,
  and what the render thread was doing in the slow ones.
- `SlowTickRecorder` writes where the server thread spent its time whenever one server tick takes
  a quarter of a second or longer. In the pack it showed that the long server stalls come from
  other mods (Xaero's World Map saving chunks on the server thread, TFC Volcanoes on chunk load),
  not from this one.
- Log lines for entities that a player starts or stops tracking in another world
  (`MixinTrackedEntity`) and for entities added to another world on the client
  (`MixinClientPacketListener`).

## 6.0.7-tfc.2
- The first-start screen's icon showed as a magenta/black square (upstream bug: it loads
  `immersive_portals:icon.png`, but the icon was only at the jar root). The icon is now also at
  `assets/immersive_portals/icon.png`.

## 6.0.7-tfc.1
- New mod ids so it can't be mistaken for upstream: `tfcimmersiveportals`, `tfcimmersiveportals_util`,
  `tfcimmersiveportals_extras` (upstream: `immersive_portals_core`, `q_misc_util`, `imm_ptl`).
  Display name "TFC Immersive Portals". Java packages (`qouteall.*`) and the `immersive_portals`
  registry/asset namespace are unchanged. (Corrected in tfc.3: other mods find Immersive Portals by
  its mod ids, not by its class names. See tfc.3 for what that broke and how it is handled.)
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
- Distant Horizons 3.4.1 draws no far terrain inside portal views (its own Immersive Portals support,
  by design).
- With AsyncParticles, no particles are drawn inside portal views (AsyncParticles' own design for
  Immersive Portals).
- With a shader pack on, upstream switches to its compatibility renderer: portals seen through
  other portals are not drawn.
- Vivecraft also looks for the id `immersive_portals`. Not handled; it only matters in VR.
- Upstream's mod info checker still shows its compatibility chat warnings (Iris, "many mods", Create,
  Entity Culling, Simple Voice Chat, Vivecraft) once per world join.
- With a shader pack on, the first look at a portal shows an empty panel for about 3 seconds:
  upstream creates the other world's renderer and shader pipeline at that moment.
- Immersive Optimization's block entity option (`enableBlockEntities`, off in the pack) is not
  covered: with it on, machines behind a portal would tick slowly.
- Upstream's first-start screen ("Welcome using Immersive Portals mod!") still shows once per
  install until "I know" is clicked (`initialScreenShown` in `config/immersive_portals.json`).
- A few mods in the pack handle their own client packets in the world the player stands in, like
  NeoForge did: Astikor Carts (cart pulling links), Sophisticated Core (Create mounted storage),
  Caupona (block data), Data Anchor, Farmer's Delight (rich soil particles). For things in a world
  seen through a portal these updates are dropped until the thing is sent again. Not handled.
