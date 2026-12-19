# TFC Immersive Portals: changes from upstream

A fork of [Immersive Portals for NeoForge](https://github.com/iPortalTeam/ImmersivePortalsModForNeo) 6.0.7
(tag `v6.0.7`, commit `aede93a4`) by qouteall, Nick1st and the iPortalTeam contributors, under the
Apache License 2.0. Fork by Travelboy22 for the TerraFormaRoma modpack. Not an official release: report
problems with this fork to Travelboy22, not to the Immersive Portals team.

## 6.0.7-tfc.9
For Simple Voice Chat (2.6.22 in the pack), after the pack's question whether voice works between
two players near a portal. Found by reading both mods, then measured with two players and the test
bridge's voice tools (one player sends a tone, the other player's client counts what it plays).
- A voice no longer cuts out near a portal. Simple Voice Chat plays each speaker on a thread of its
  own. For every piece of sound (one every 20 ms) that thread looks the speaker up in
  `Minecraft.level`, measures the distance from the game's main camera and sets the listener's place
  for the sound engine from that camera. A piece whose speaker it does not find, or finds too far
  away, is dropped without a trace. This mod puts the world behind a portal into `Minecraft.level`
  and the view's camera in place of the main camera for as long as it draws a portal's view
  (`MyGameRenderer.switchAndRenderTheWorld`), and the world of a packet while it handles a packet
  for another world. A piece of sound that arrived in that time found nobody. Three changes:
  - `GameRenderer.getMainCamera()` hands the player's own camera to every thread but the render
    thread (`MixinGameRenderer`, `RealViewForOtherThreads`). The render thread gets what is in
    the field, as before. This is not tied to Simple Voice Chat: any mod that asks for the camera
    from a thread of its own meant the player's.
  - Simple Voice Chat's speaker thread (`voice.client.AudioChannel`, methods `run` and
    `writeToSpeaker`) asks the world the player is in (`MixinVoiceChatAudioChannel`, an optional
    hook). `Minecraft.level` is a field, so this has to sit in the reader. The log says at start
    whether the hook is in place.
  - Near a portal, on every tick, upstream moved the player's own camera to the far side and back
    to make particles there (`ClientWorldLoader.tickRemoteWorldRandomTicksClient`). A piece of
    sound checked in that moment was thousands of blocks from its speaker and was dropped. Now a
    copy of the camera stands at the far side and is the main camera for that step
    (`IECamera.ip_copyStateFrom`, a new copy every time so that nothing holds on to a world the
    player has left); the player's own camera is not moved. The measurement found
    this one: with only the first two changes, 4 to 9 of about 1500 pieces were still dropped
    near a portal (also 16 blocks from it), and none 60 blocks away.
- With the test aid on (`-Dtfcip.crossingRecorder`), the log counts how often another thread met a
  portal view ("Other threads met a portal view"), at most one line in five seconds.

Measured (2026-12-19, two players in clones of the pack, shader pack on, at a lit Nether portal,
the speaker 2 blocks behind the listener; pieces of sound played, of those that arrived; the
numbers for this version are from the released jar unless a line says otherwise):
- No portal in the listener's view: tfc.8 254 of 255 (twice), this version 1505 of 1505.
- The portal fills the listener's screen: tfc.8 173, 170 and (roles swapped) 160 of 255, this
  version 1505 of 1505 and (roles swapped) 255 of 255.
- Both players on the Nether side, the portal in view: tfc.8 195 of 255, this version 1505 of 1505.
- One player on each side of the portal: nothing arrives, in both directions, with both versions
  (see "Not changed" below).
- 63 blocks apart: nothing arrives (the pack's voice distance is 48). Measured with tfc.8 and with
  the build before the last small change.
- The build before the last small change (it kept one camera copy for reuse, the released one
  makes a new one every time; nothing else differs) gave the same numbers: 1505 of 1505 in the
  three long cases, 255 of 255 with the roles swapped.
- The Porta Amicorum session repeated its cases at a Friends' Gate in its own two games (full
  pack plus Porta Amicorum): 525 of 525 played in each of its four cases, first with the build
  before the last small change and, after the release, again with the released jar. With tfc.7
  it had lost 3.5 %, 1.3 % and 41.0 % in the three it measured.

Checked with the released jar:
- One player, the pack's settings: no chat line from the mod with a lit Nether portal in view,
  the Nether seen from the overworld and the overworld from the Nether, a walk in and back.
- Particles are still made at the far side: standing in the overworld the game counted 1386
  particles, and 2358 with a spore source at the Nether side of the portal.
- Two players: a world opened next to the portal, the second player joined facing it and walked
  through it, and was seen through the portal from the Nether side while standing in the overworld.
- Every game ended with "Stopping!", without a crash report and without a Simple Voice Chat
  error in the log.
- Old upstream lines seen in the logs, none of them new: "Chunk loading failure" from the chunk
  tickets (`ImmPtlChunkTickets`, in the test logs since tfc.4), and "Raycast too far" once when
  a player joins while facing a portal (in the test logs since tfc.1: the crosshair ray is
  measured from a camera that has no place in the new world yet, and is cut short). No effect
  seen from either.

Not changed, and not a fault of either mod: Simple Voice Chat's server sends a spoken sound only
to players in the speaker's own dimension (`Server.processProximityPacket`,
`ServerPlayerManager.getPlayersInRange`). Two players who see each other through a portal between
the overworld and the Nether do not hear each other. A voice group reaches across. Letting a voice
pass through a portal would be a new feature.

Noted: a fresh install sends and plays nothing until the player has gone through Simple Voice
Chat's own setup once (`onboarding_finished` in its client settings).

Noted for later changes: Porta Amicorum relies on where this mod ticks the worlds behind portals:
from `MixinMinecraft.onAfterClientTick`, right after `ClientLevel.tick` inside `Minecraft.tick`,
so before NeoForge's `ClientTickEvent.Post` and never before `ClientTickEvent.Pre`. Tell that
session before moving that hook.

## 6.0.7-tfc.8
Four changes around Vivecraft and the chat warnings, asked for by the pack.
- The red chat line about Vivecraft can be switched off. Upstream's info file lists Vivecraft as
  "severely incompatible", and such lines went to chat at every world join whatever the config
  said (`IPModInfoChecking`, on the client and on a dedicated server). They now follow
  `enableWarning` and `disabledWarnings` like the other warnings. The log keeps a line about it.
- `checkModInfoFromInternet=false` now really stops the request. The client's check was started
  before the config file was read (the client entry point runs first in `IPModEntry`), so it still
  saw the default and fetched `https://qouteall.fun/immptl_info/1.21.1.json` at every start. That
  is also why the Vivecraft line stayed in the pack with every switch off. `IPModEntry` now starts
  the check after the config is read. The request itself is a plain GET with the user agent
  "Immersive Portals mod" and carries nothing about the player.
- The notice "Switched to compatibility portal rendering mode" follows `enableWarning` too. With a
  shader pack on, upstream falls back to its compatibility renderer the first time a portal comes
  into view and says so in chat (twice in the pack, at every start). Found in the check of this
  version: a launch check that never looks at a portal does not meet it. The fallback itself is
  unchanged, and the log keeps the line.
- Vivecraft's own Immersive Portals support is switched on. Vivecraft 1.3.19 has code for
  Immersive Portals: while a portal view is drawn it leaves out its eye stencil, its first-person
  body handling and its extra pick of the block the player looks at. It uses that code only when a
  mod with the id `immersive_portals` is loaded, and this fork has its own id.
  `MixinVivecraftImmersivePortalsHelper` makes that check answer yes. The two things Vivecraft then
  asks (`PortalRendering.isRendering()`, `IPGlobal.renderYourselfInPortal`) have the same names here
  as upstream. The user asked for this knowing that it is **not tested in VR**: nobody here has a
  headset. With VR off it changes nothing: each of the four places that ask the check
  (`VRPlayerModel.animateVRModel`, `VREffectsHelper.isFirstPersonEntityPass` and `drawEyeStencil`,
  `GameRendererVRMixin`) also needs a VR render pass before the answer counts, and without VR
  Vivecraft's render pass is always the plain one.

About VR itself: upstream's issue 1427 ("Vivecraft compatibility", still open, the repository is
archived) has reports from 1.19.2 to 1.20.4 of wrong landing places and visual faults when walking
through portals in VR, and of black portals with shaders; some say it works with the compatibility
renderer (`compatibilityRenderMode`). Nothing there or here says what happens on 1.21.1.

Checked (2026-12-19, the jar that is handed on, in a clone of the pack with one player, shader
pack on, VR off):
- Against the tfc.7 jar: three new entries (the two Vivecraft classes and their folder); changed
  are `IPModInfoChecking`, `IrisPortalRenderer`, `IPModEntry`, `IPModEntryClient`,
  `IPCompatMixinPlugin`, the compat mixin list and the version.
- With the pack's settings (`enableWarning`, `shaderpackWarning`, `checkModInfoFromInternet` and
  `enableUpdateNotification` all false): the log has no "iPortal mod info fetched" line (with
  tfc.7 the pack's log had one at every start) and says "Vivecraft is present. Its own Immersive
  Portals support is switched on". After joining a world with a lit Nether portal in view the
  chat had no line from this mod; the compatibility renderer notice was in the log, twice.
- With `checkModInfoFromInternet` and `enableWarning` on and `disabledWarnings` = `["vivecraft"]`:
  the info file was fetched after "iPortal Config Applied", the log named Vivecraft as severely
  incompatible, and the chat had the Iris, "many mods", Create, Entity Culling and Simple Voice
  Chat warnings and the compatibility renderer notice, but no Vivecraft line.
- The Nether portal showed the other side from both worlds, and a walk in and back worked. Both
  games ended with "Stopping!" and no crash report.
- Not checked: anything in VR.

## 6.0.7-tfc.7
One fix, found by Porta Amicorum. It is in code that this fork had taken over from upstream
unchanged, and it only shows with more than one player.
- The game's own rule for hiding an entity from a player is asked again. The game asks every
  entity whether a given player may be told about it (`Entity.broadcastToPlayer`): a spectator
  is not sent to players who are not spectators, a portal made for one player
  (`/portal set_portal_specific_accessor`) is not sent to the others, and a mod can hide what it
  likes. Immersive Portals decides itself who is told about which entity, and since its entity
  tracking was rewritten for 1.20.2 (upstream commit `33d8af5e`, October 2023) it did not ask.
  A hidden entity went to everyone who had its chunk. Porta Amicorum hides the camera of a gate
  view this way; the camera was sent all the same and hung in the gate as a head, until Porta
  Amicorum made it invisible as well. `MixinTrackedEntity.recWatches` now asks the rule, at the
  point where vanilla's `ChunkMap.TrackedEntity.updatePlayer` asks it. Nothing changes for an
  entity that no rule hides: in the pack only the game itself (spectators), this mod (portals
  made for one player) and Porta Amicorum (gate cameras) have such a rule.

Noted, nothing changed: Porta Amicorum sends the land at a gate to a view camera through the
game's own chunk sender before this mod's chunk sending starts, and sends TerraFirmaCraft's
climate model itself first. `IPTfcCompat.beforeChunkSent` runs only from
`PlayerChunkLoading.sendChunkPacket`, so a change to when the climate model goes out has to
look at that early send as well.

Checked (2026-12-19, the jar that is handed on, in the pack with one player):
- Against the tfc.6 jar only `MixinTrackedEntity.class` and the version in `neoforge.mods.toml`
  differ; the built `recWatches` ends with the call of `Entity.broadcastToPlayer`. In the game
  and NeoForge only `ServerPlayer` overrides that rule, and no other mod of the pack uses it.
- A test portal (`/portal make_portal`) that was made for another player
  (`/portal set_portal_nbt {specificPlayerMost:1L,specificPlayerLeast:2L}`) was gone from the
  client's portal list (`/imm_ptl_client_debug list_portals`) at the next look, and back as
  soon as the rule was lifted (`/portal set_portal_specific_accessor`). Made for the player
  itself it stayed. The server kept the portal all the time.
- The Nether portal showed the other side from both worlds, a walk in and back worked, and in
  spectator mode the client still had the entities around the player.
- The log is level with the last tfc.6 test: the same 278 error lines of the pack, from this
  mod only the usual timer reset, entities tracked across worlds as before, closed normally,
  no crash report.

Checked with two players (2026-12-19, 00:20 to 00:37, by Porta Amicorum in its two clones of the
pack, this jar in both, next to its own jar of commit `d25adf7`; both logs were read here too):
- While a friend's gate camera was connected to the host's world, the host client's entity list
  (`/imm_ptl_client_debug report_client_entities`) held the host's player and no second player.
  The same with the host in spectator mode, after a teleport away and back, and no pale head
  stood in the gate. The game's own rule would send a spectator to a spectator, so it is Porta
  Amicorum's rule that answers now.
- Two rounds of a walk in and a walk home passed with the frame times of tfc.6, and the visitor
  stood on the host's screen at the first look after each step.
- Both games: no mixin failure, from this mod only the two known harmless lines (timer reset,
  one "Chunk loading failure"), closed normally, no crash report.

## 6.0.7-tfc.6
Two fixes found with Porta Amicorum's frame recorder. Both are in code that this fork had taken
over from upstream unchanged, and neither is about gates: they hold for every portal and world.
- The render thread no longer waits for other threads when a chunk arrives or leaves.
  `ImmPtlClientChunkMap` keeps a second chunk map for the threads other than the render thread.
  It sat behind a lock, and the render thread took the same lock for every chunk it loaded or
  dropped. In this pack the other threads look chunks up all the time: TerraFirmaCraft finds a
  block's climate through its chunk (`ChunkData.get(level, pos)`), for every colour sample of
  every leaf, grass and water block while a section is built, on all of Sodium's build threads,
  and Distant Horizons' loader threads do the same. A Java lock is not handed out in turn, so
  the render thread could wait a long time for it. Measured once by Porta Amicorum's recorder,
  two seconds after a walk through a gate while terrain was being built: frames of 69 and 154 ms
  with 33 and 120 ms of them inside `modifyChunkMap`. That was while Porta Amicorum still
  unpacked its chunks on the render thread. Since it stopped doing that, its recordings show no
  time in `modifyChunkMap` on either version, so this change takes away a stall that can
  happen under heavy chunk traffic; it does not make ordinary play faster (see "Checked").
  The other threads now read a copy of the map that is never changed after it is handed out,
  and every load or drop hands out a new copy (two arrays as long as the map, 5 to 10
  microseconds for a thousand chunks). The copy is handed out before the load or drop returns,
  so a section that is built right after its chunk arrived finds the chunk. No lock is left in
  the class. The methods keep their names and parameters; `modifyChunkMap` runs its function
  once now, not once per map.
- The first portal view of a world is no longer drawn at full brightness. `DimensionRenderHelper`
  makes a light texture for each world other than the player's. A new light texture is all white
  and the game fills it in only after its first tick, so the view was drawn without any darkness
  until the next client tick: up to 50 ms, a few frames, a bright flash at night. The new
  texture now gets its first tick when it is made.

Looked at and left as upstream: the occlusion query that decides whether a portal is in sight
(`PortalRenderInfo.renderAndDecideVisibility`) can wait for the graphics card. In the same
recording 10 slow frames waited there, 5 to 51 ms. That wait is the graphics card being behind,
and it is paid at whichever point of the frame first asks the card for an answer: 337 of the 400
slow frames paid it in More Darkness' eye adaptation instead, which reads the screen brightness
back every frame (`PerceptionEffects.readBackLuminance`, 11.5 ms on average with two games on
one card), and the 10 frames that waited in the query show no wait there. Not waiting in the
query would move the wait, not remove it.

Checked (2026-12-18, the same jar that is released, on a hard disk, Radeon RX 5700 XT):
- The class file has no `monitorenter` and no `synchronized` method left.
- A test bench with the game's fastutil 8.5.12, 6 reading threads and one thread loading and
  dropping chunks: with the lock 18 to 21 million lookups a second and a longest write of
  7.6 ms; with the copy 257 million lookups a second and a longest write of 2.3 ms. A chunk
  that stays loaded was found by every lookup in both.
- Two games on one computer (Porta Amicorum's two pack copies, shaders off), tfc.5 and then
  tfc.6 back to back, four walks through a gate each. Frames over 40 ms in the first 8 seconds
  after the step: 6, 1, 3, 1 on tfc.5 and 5, 1, 5, 2 on tfc.6. Gate view complete, colours and
  brightness right, no error and no crash. An earlier single run on tfc.6 had looked worse
  (24 such frames on the first walk); a browser tab was using the graphics card then, and it
  did not come back with the tab closed.
- One game (a copy of the pack, shaders on, render distance 10): a full terrain rebuild
  (F3+A, both worlds, 20 build threads, CPU time of every thread sampled from outside) took
  0.9 s and 3.1 CPU-seconds of build work on tfc.5, and 1.0 and 1.2 s with 3.1 and 2.6
  CPU-seconds on tfc.6. The same work in the same time: one game alone does not wait on the
  lock in a way that can be measured.
- One game, the first walk through a Nether portal and back after a fresh start, same steps at
  the same times: longest frame 60 ms in and 60 ms back on tfc.5, 64 ms in and 56 ms back on
  tfc.6. Leaf, grass and water colours were right in both worlds and through the portal, also
  after a flight over 540 blocks of new terrain, and the log has no line from the chunk map.
- Not from this fork, seen while checking: with a second game open on the same hard disk, the
  first walk back froze for a second in Xaero's World Map (`MapProcessor.changeWorld`) and for
  a third of a second each in a sound load and in a pack script. The same walk with one game
  has none of them, on either version.
- The light texture fix was checked by reading the code and by the gate walks, which show no
  bright frame. Porta Amicorum guards against the same thing on its own, so those walks do not
  prove this fix alone, and the single white frame was never caught in a picture before it.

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
- Vivecraft in VR is not tested. Upstream lists the two mods as severely incompatible; Vivecraft's own
  support for Immersive Portals is switched on since 6.0.7-tfc.8 (see there).
- Upstream's compatibility chat warnings (Iris, "many mods", Create, Entity Culling, Simple Voice
  Chat, Vivecraft) show once per world join unless the config switches them off (`enableWarning`,
  `disabledWarnings`, `checkModInfoFromInternet`). Since 6.0.7-tfc.8 the switches cover all of them.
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
