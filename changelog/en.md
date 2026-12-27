# Living Horizon — Changelog

## Unreleased

## 0.24.0 — 2026-12-27

### Server

#### Added
- Added offline players to the locator bar of players with the mod. Server owners can turn this off with `offlineInLocatorBar` in `config/livinghorizon-server.json`, and nobody is shown where the game rule for the locator bar is off. (Minecraft 1.21.6 and later.) (#572)

#### Fixed
- Fixed players who have just died shown standing where they fell until they respawn. (#548)
- Fixed distant foxes, frogs, wolves, cows, pigs and chickens the server shares appearing in their usual look instead of their biome's. (#571)

### Client

#### Added
- Added *Gradual Appearance*: distant mobs appear and disappear little by little, instead of all at once, when they come within the distance they are shown at or leave it. On by default, under *General*, for simplified mobs; through a spyglass, they still appear all at once. (#573)
- Added Minecraft 26.4.1 support, on Fabric, NeoForge and Forge. (#555)
- Added the nearest offline players to the locator bar, as a hollow ring where players online are a full dot, with *Offline in Locator Bar* to turn them off. The bar now shows even with nobody else online. On a server without the mod, or with an older version of it, they only appear while the bar already shows. (Minecraft 1.21.6 and later.) (#572)
- Added your frame rate to the corner of the mod's settings, to see what each one costs. (#558)
- Added *Target FPS*, off by default: choose a frame rate, and the mod draws more distant mobs, entities, players and birds, and farther, while the game keeps up, and fewer while it runs slower. The settings show it as it happens, and yours are back as soon as you turn it off. (#558)
- Added the video memory your graphics card has left, always in view above the settings, with about how much the simplified images take with the settings you choose, and an error when it is full or when these settings may take more than is left. Not every graphics card says how much is free. (#558)
- Added a welcome message the first time you open the mod's settings, with a link to the Discord server, to ask a question, report a problem or help improve the mod. (#537)

#### Changed
- Large crowds of distant mobs take much less of the game's time, whether they are out of view, hidden behind hills or standing still. With *Show Guessed Mobs* on and a large *Mob Render Distance*, the game also no longer hitches slightly every second. (#531)
- Guessed mobs now look as they do in the biome they stand in: foxes, frogs, wolves (Minecraft 1.20.6 and later), cows, pigs and chickens (Minecraft 1.21.5 and later). (#571)
- Guessed mobs now walk to the real mobs as you get close, instead of vanishing as the real ones appear. When there are more of them than real mobs, the extra ones join the real mobs of their kind close by, or disappear. (#571)
- *Skip Hidden Mobs* weighs less on your frame rate, most of all without Voxy, Distant Horizons or another far-terrain mod. (With OpenGL.) (#549)
- The *Simplified Images* screen has a new look: search a figure, turn it with the mouse to see it from any side, and look at each of its images. It also opens from *Debug Options*. (#558)
- Looking through a spyglass no longer turns distant mobs back into full 3D models: *Simplification Distance* and *Simplification Size* now apply there as anywhere else. (#565)
- The video memory of simplified images now follows what your graphics card has free, and some is given back when it runs low. Turn *Automatic Picture Memory* off to set it yourself; amounts you had already changed are kept. (#558)

#### Fixed
- Fixed distant boats drawn once for each player aboard, or turning as a player in them looks around. (#548)
- Fixed a standing copy of a mob appearing for a moment near where it had just died. (#548)
- Fixed *Guess Nearby Mobs* never ending on a server that shares its seed, with no more mobs guessed until you rejoin. (#571)
- Fixed distant mobs floating in the sky where the terrain has not loaded yet, within the render distance. (#571)
- Fixed mobs past *Mob Render Distance* still being drawn as simplified images while the server was sending them. (#573)
- Fixed distant mobs appearing as full 3D models while their simplified images were being made, which slowed the game down with thousands of them, with or without shaders. They now appear once their image is ready. (#565)
- Fixed walking mobs in octahedral images looking stretched or cut off at each step when seen from above, with *Animated Pictures* on. Their walk takes a little more video memory. (#532)
- Fixed *Mob Render Distance* and *Max Mobs* showing no more mobs until you close the settings, in single player. (#558)
- Fixed endermen's eyes looking larger and brighter on octahedral images than on their 3D models. (Without shaders.) (#544)
- Fixed a dark edge round slimes and other see-through parts of simplified images. (#544)
- Fixed simplified images of distant villagers sometimes losing the clothes of their biome or profession. (Minecraft 1.21.9 and later.) (#514)
- Fixed looking through a spyglass drawing thousands of distant mobs around what it shows, which slowed the game down. (#565)
- More bug fixes and improvements.

#### Compatibility
- **Shader packs**: Fixed far mobs still keeping their 3D model when thousands were in view with *Simplified Mobs* on *Octahedral*. Their images may now be a little less sharp in such crowds, and take up to 256 MB of video memory. (#565)
- **Distant Horizons**: Added support for version 3.5 and its much larger render distance: with *Only Over Terrain* on, distant mobs no longer stay hidden on far land it shows at a low detail. (#563)
- **Distant Horizons**: Fixed distant mobs vanishing in front of its terrain, without shaders and with *Hide Behind Far Terrain* on. (Minecraft 26.2 and earlier.) (#563)
- **Distant Horizons**: Fixed distant mobs sometimes being slow to appear or to start walking. (Distant Horizons 2.4 to 3.2.) (#563)
- **Distant Horizons**: Fixed distant mobs showing through its hills with its versions 3.0 to 3.2. (Minecraft 26.1.) (#563)
- **Distant Horizons**: Fixed distant mobs without its fog, sharp against its fogged terrain. (Minecraft 1.21.3 to 1.21.11.) (#563)
- **Distant Horizons**: Fixed every distant mob vanishing, with *Only Over Terrain* on, when it updates to a version Living Horizon cannot read yet. Same with Voxy, Lodistance, Farfield, Far View and Ecstatic. (#563, #569)
- **Voxy and Distant Horizons**: Added guessed mobs on servers without the mod, or that do not share their seed, from the biomes of the distant terrain. They suit the place, but are not the server's real mobs. (#571)
- **Distant Horizons**: Fixed seagulls missing from distant coasts. (#571)
- **Forge**: Added support for Minecraft 26.4 too. (#555)
- **Ixeris**: Fixed simplified images of distant mobs appearing entirely red. (Minecraft 26.3 and later.) (#514)
- **Shader packs**: Fixed octahedral images of distant mobs looking brighter and flatter than their 3D models, by day most of all, and their glowing eyes fading at night. (Minecraft 1.21.6 and later.) (#544)
- **Small Ships**: Fixed distant ships with players aboard drawn several times, out of place or facing the wrong way. (#548)
- **Voxy**: Fixed distant mobs never showing past the render distance with its older versions. (Voxy 0.2.6 and earlier.) (#569)
- **Voxy**: Fixed the game freezing for good when you turn Voxy off in its settings, or reload it with `/voxy reload`, while in a world. (#569)

## 0.23.0 — 2026-12-25

### Client

#### Added
- Hmm… did something just cross the night sky? 😉

## 0.22.1 — 2026-12-23

### Client

#### Changed
- Simplified images of distant mobs are ready sooner, most of all with Vulkan. (#554)

#### Fixed
- Fixed a crash when mobs that glow, such as blazes, are drawn as simplified images in the distance, in worlds with many different mobs. (#545)
- More bug fixes and improvements.

#### Compatibility
- **Shader packs**: Fixed far mobs keeping their 3D model when many were in view with *Simplified Mobs* on *Octahedral*. (#554)

## 0.22.0 — 2026-12-20

Minecraft 26.4 support, a simplification mode for each kind of figure, and lighter, sharper simplified images.

### Server

#### Changed
- The full update the server sends every five seconds is now spread across those seconds, a few players at a time, so busy servers stutter less. (#481)

#### Fixed
- Fixed lag spikes every few seconds on servers with many mobs, and every minute while saving what they share. Servers also start faster: the players a world had before the mod are read only the first time. (#212)

### Client

#### Added
- Added Minecraft 26.4 support, on Fabric and NeoForge, with the settings in Sodium's video settings too. Forge and Quilt are not supported on this version yet. (#369)
- Added the performance impact of each *Simplification* setting to its tooltip, from *Low* to *High*, as Sodium does for its own, to make it easier to choose what to lower on a weaker computer. (#444)

#### Changed
- Octahedral images now take much less video memory, with no visible change, even with resource packs of many colours, so many more fit within *Mob Picture Memory* and *Player Picture Memory*. (#464)
- *Simplified Mobs*, *Simplified Entities* and *Simplified Players* now each choose between *OFF*, *Classic* and *Octahedral*, and *Simplified Birds* between *OFF* and *Classic*: mobs can keep octahedral images while players use classic ones. The separate *Octahedral Mode* button is gone; your current choices are kept. (#444)

#### Fixed
- Fixed simplified images sometimes showing pieces of another mob, such as a blaze with parts of a cow. (Minecraft 1.20.1 to 1.21.5.) (#493)
- Fixed distant mobs blinking when a hill hides most of them. (#529)
- Fixed distant mobs vanishing and coming back over and over, even while you stand still, in worlds where you met many mobs. (#529)
- Fixed mobs vanishing for a moment near *Simplification Distance* as they turn from their simplified image back into their model. (#501)
- Fixed distant mobs running to their place as you come near them in single player: they now walk there. (#529)
- Fixed mobs vanishing near the edge of a short render distance, then coming back somewhere else, when you walk to and fro. (#529)
- Fixed octahedral images looking thinner and blurrier than their models, most of all from the front: a horse or a chicken seen face on no longer shrinks to a sliver, and a villager's eyes or a pig's snout are as sharp as in classic images. (#464)
- Fixed distant mobs staying full 3D models once *Mob Picture Memory* was full, after changing *Normal Map* or *Octahedral Grid*, turning a shader pack on or off, switching the simplification mode or meeting a new kind of mob. (#464)
- Fixed the simplified images of blazes and allays, and the eyes of spiders and endermen, fading into the night instead of glowing as the mobs themselves do, with or without shaders. (#492)
- Fixed the simplified images of distant mobs and players never coming back after a resource pack change with Vulkan, until you restarted the game. (Minecraft 26.2 and later.) (#494)
- More bug fixes and improvements.

#### Compatibility
- **Book of Dragons**: Fixed distant dragons showing through Voxy's and Distant Horizons' hills. (Forge 1.20.1 and NeoForge 1.21.1.) (#443)
- **Alex's Mobs**: Fixed anacondas, bone serpents, cave centipedes and void worms showing only their head or coming apart far away, each part wandering off on its own; they keep their whole body, in their own colours, and stay where they were last seen. (#435)
- **Cobblemon**: Fixed distant Pokémon turning into a random other Pokémon once out of sight; they now keep their species, form and shiny colours. (#432)
- **Distant Horizons**: Lighter on the frame rate alongside it: on Minecraft 26.3, hiding mobs behind its hills and keeping them out of its fade now only touches the part of the screen where they stand. (#438)
- **Distant Horizons**: Fixed a hard edge, most visible on water, where the game's terrain meets its own: the two now blend smoothly again. (Minecraft 26.3 and later, without a shader pack.) (#530)
- **Farfield**: Added support for it. Distant mobs appear on its far terrain and walk on its ground instead of vanishing past the render distance, and distant mobs and players hide behind its hills like behind any other. (Without shaders.) (#451)
- **Shader packs**: Octahedral images now turn smoothly as you walk round them, as they do without shaders, instead of jumping from one picture to the next, and keep their model's shading, so *Shader Lighting* no longer changes them. (#501)
- **Quark**: Fixed the simplified images of distant cows, pigs and chickens all wearing the variant texture of the first one pictured; the same goes for any other mod that gives each mob a texture of its own. (#431)
- **Distant Horizons with Iris**: Fixed distant mobs showing through its hills with a shader pack. (Minecraft 26.3, with Iris 1.12.) (#484)

## 0.21.1 — 2026-12-18

### Client

#### Fixed
- Fixed distant mobs behind hills and buildings being drawn again for a moment when you turn the camera fast or move around, with *Skip Hidden Mobs* on, which cost frames for nothing. (#520)
- More bug fixes and improvements.

#### Compatibility
- **Distant Horizons**: Fixed *Skip Hidden Mobs* drawing every mob behind its hills for nothing; the frame rate they cost is back. (Minecraft 26.3 with OpenGL, without shaders.) (#520)
- **Distant Horizons**: Fixed water near the edge of the render distance flickering against its water. (Minecraft 26.3, without Iris.) (#520)

## 0.21.0 — 2026-12-16

### Client

#### Fixed
- Fixed copies of distant mobs staying frozen on the spot for good, playing their animation, even right next to the real mob, in a world explored for a while or on a server sharing many mobs. (#503)
- Fixed guessed mobs standing two or three on exactly the same spot, or right on top of the real mob in land explored since, for example after a trip to another dimension. (#503)
- Fixed a mob that another mod replaced or kept out of the world staying drawn forever far away, next to the real one, even after *Forget All*. (#503)
- More bug fixes and improvements.

## 0.20.1 — 2026-12-15

### Client

#### Compatibility
- **Hybrid Aquatic and other mods**: Fixed a crash when a player sitting or riding in the distance comes into view. (Minecraft 1.20.1 to 1.21.1.) (#465)

## 0.20.0 — 2026-12-06

Simplified images reworked from the ground up with Octahedral Mode, and large crowds of distant mobs much lighter on your frame rate.

### Client

#### Added
- Introducing Octahedral Mode! Distant mobs and entities are pictured from all round and from above, so their simplified images no longer jump from one angle to the next and look right from a hill or a tower. *Octahedral Settings...* sets how many pictures are taken; experimental, on by default, and takes more video memory. (#388)
- Added simplified images of distant players crouching, swimming, sitting and lying, so a far player keeps the right shape instead of turning into a standing picture (*Player Postures*, on by default; turn it off to save video memory). (Minecraft 1.21.2 and later.) (#414)
- Added endermen on the End's far islands with *Show Guessed Mobs* on: a guess, not where they really are. (#386)
- Added a *Filter* button in *Distant Mobs & Entities* that lists one category of mobs (hostile, friendly, water or other), and *Hide All* then hides them in one click, other mods' fish and squids included. (#385)
- Added a screen to follow *Guess Nearby Mobs* and *Scan Nearby Mobs*: a fence in the world shows the chunks done as it goes, and *Stop* ends it at any time. *Start* is greyed when every chunk is guessed already, and a new guess skips the chunks done before. (#389)

#### Changed
- Simplified images are prepared much faster and mostly alongside the game, nearest and in view first, for shorter stutters (fastest on Minecraft 1.21.11 and later); a chat message warns of the very first one, and mobs no longer show as full models while they wait. (#388, #414)
- Large crowds of distant mobs cost less every frame, and choosing which ones to draw no longer holds the game for a few milliseconds every second. (#406, #415)
- Offline players resting around you take about half as much of the game's time. (#415)
- Every preset now turns *Octahedral Mode* on and simplifies mobs from 24 blocks (Potato) to 64 (Ultra), including those the game draws itself near you; custom setups keep their own values. (#388)
- Through a spyglass, distant mobs and entities keep their full model while they look large on screen; only very small ones are still simplified. (#414)
- *Picture Preview* is now *Simplified Images*: each mob and entity turns round on its own card, says whether its images are octahedral or classic, and a click shows every picture made for it. (#388)
- The puff of smoke when a distant mob turns out to be gone is now off by default; turn *Vanishing Puff* on in the mobs' *Advanced* settings to get it back. (#392)

#### Fixed
- Fixed birds hovering half a block above slabs and stairs. (#422)
- Fixed giants, horses and other large mobs switching back to full models past *Simplification Distance*, close by or with a raised *Minimum Size*. (#388)
- Fixed trader llamas and other mobs on a lead vanishing past the render distance. (Minecraft 1.21.5 and later.) (#395)
- Fixed the mobs the game draws around you waiting for their simplified image when you turn round. (#414)
- Fixed clicking a mob set to *Still* in *Distant Mobs & Entities* setting it back to *Roaming* instead of hiding it. (Minecraft 1.21.10 and older.) (#385)
- Fixed the *Mobs* and *Entities* tabs of *Distant Mobs & Entities* showing as bare text instead of buttons. (Minecraft 1.20.1.) (#385)
- More bug fixes and improvements.

#### Compatibility
- **Distant Horizons**: Fixed mobs on its far terrain hidden as if over the void with *Only Over Terrain*, where it keeps land at a lower detail. (#387)
- **Voxy and Distant Horizons**: Fixed guessed mobs staying unseen for a long while as you explore new land, through the spyglass too; where their terrain was shown once, mobs now appear straight away, in later sessions too. (#387)
- **Forge**: Fixed the mod doing nothing: a warning as the game starts, menus showing raw keys and, from Minecraft 1.21.6, no distant mobs or players at all. (Minecraft 1.20.4 and later.) (#391)
- **Forge and NeoForge**: Fixed the *Living Horizon...* button overlapping *Done* in the *Options* screen after coming back from one of its menus. (#376)
- **Shader packs**: Octahedral Mode shows the nearest picture, lit by the pack. (#388)
- **NVIDIA graphics cards**: Fixed *Skip Hidden Mobs* falling back to a much slower way of hiding mobs behind terrain, which cost many frames with hundreds of distant mobs. (Minecraft 26.3.) (#414)

## 0.19.0 — 2026-11-28

Simplified images that keep walking, offline players in the player list, and a new *Potato* preset for the weakest computers.

### Server

#### Added
- Added offline players to the player list (Tab) of players with the mod. Server owners can keep that list to those online with `offlineInTabList` in `config/livinghorizon-server.json`; players with an older version of the mod always list them. (#361)

### Client

#### Added
- Introducing animated simplified images! Distant mobs, players and entities drawn as simplified images now walk, ride with their mount's legs moving and row their boats, instead of gliding along frozen in one pose. Each one that moves takes three times the video memory for its images; *Animated Picture Distance* sets how far they keep moving, *Animated Pictures* turns it off, and *Picture Preview...* shows which ones are animated. (#353)
- Added players who logged off to the player list (Tab), after those online, with their head and their name in grey, the last to leave first. Turn it off with *Offline in Player List*; even alone in a world, the list now opens when it has offline players to show. (#361)
- Added the *Potato* preset, which sets everything to its lowest for the weakest computers: nearly every distant mob is then a simplified image, which still walks, rather than a full model. (#353)

#### Changed
- The settings players rarely change now sit behind an *Advanced...* button in each section, on the mod's screen and on its page in Sodium's video settings, and *Debug Options* keep only the tools to look at what the mod does. No setting changes its value. (#378)
- All Minecraft versions and loaders are now published as beta, so they show up on CurseForge and in launchers that hide alpha versions. (#375)
- The (offline) after the name above offline players can now be hidden with *Offline Mark*, leaving their name alone. (#361)
- Distant players online now turn gently to the angle their simplified image shows them at, as mobs do, instead of spinning all at once as the image takes over, and every figure takes the same few blocks to turn, whatever *Simplification Distance* is set to. (Minecraft 1.21.2 and later for players online.) (#353)
- A distant mob you can see that turns out to be gone (it died or wandered off while you were away) now disappears in the game's puff of smoke instead of blinking out, following the game's *Particles* setting; endermen teleport away instead. (#377)

#### Fixed
- Fixed giant mobs from other mods, such as bosses whose model is much bigger than their hitbox, vanishing in the distance as soon as their middle left the screen or a hill hid their feet: they now show whenever part of them is in view. (#373)
- Fixed mobs coming into view far away appearing in the air for an instant before jumping to their place. (#377)
- More bug fixes and improvements.

#### Compatibility
- **GeckoLib**: Mobs from mods that use it, such as Naturalist, are now shown in the distance and as simplified images (*Simplified Mobs*) instead of vanishing past the render distance (Minecraft 1.21.2 to 1.21.8), and play their walking animation as they move instead of sliding along in their idle pose (Minecraft 1.20.1 to 1.21.4). (#372)
- **Fresh Animations**: Fixed simplified images of distant mobs leaning, head down or in a different pose from one angle to the next: they now stand straight, the same from every side, and keep their own look from the pack, horns and all, instead of sometimes wearing another mob's. (#353)
- **The Graveyard**: Fixed distant crows, ravens and magpies walking on the ground: they now fly and flap their wings. (#372)
- **Useless Reptile**: Fixed distant dragons standing stiff with their wings and limbs spread out: they now play their animations. (Minecraft 1.21.11 and later.) (#372)

## 0.18.1 — 2026-11-24

### Client

#### Compatibility
- **Entity Model Features**: Fixed players and mobs drawn by Living Horizon walking with their arms only and their legs still with a resource pack that animates them: they now move as the pack says, and seated offline players keep their legs bent. (Minecraft 1.20.1 to 1.21.1.)
- **Entity Model Features and Fresh Animations**: Fixed distant axolotls, squid and fish lying on their side, flapping as if out of the water: they now swim normally.
- **Epic Fight**: Fixed offline players standing frozen in one pose while they move: they now walk, sit, sleep and ride with its animations. (NeoForge, Minecraft 1.21.1, with Epic Fight 21.)
- **Entity Texture Features and Entity Model Features**: Fixed distant mobs losing the pack's textures, or all taking the texture and pose of one other mob, as with Fresh Animations. (Minecraft 1.20.1 to 1.21.8.)
- **Entity Texture Features**: Fixed simplified images of distant mobs (*Simplified Mobs*) all wearing the texture of the first one pictured with a pack of random mob textures: each now keeps its own.

## 0.18.0 — 2026-11-21

Birds reworked: simplified on their own, much lighter on your frame rate, and settling across the whole far landscape.

### Client

#### Added
- Added *Simplified Birds* in *Performance*, on by default, which draws distant 3D birds as simplified images, like mobs. It works on its own (birds stayed full models whenever distant players, mobs and entities were all off), and perched birds now switch at the size they really take on screen, instead of staying full models farther than *Simplification Size* says. (#356)

#### Changed
- Birds now cost far fewer frames: they only fly where you can see them (without Voxy, Distant Horizons or another far-terrain mod, none are kept past the render distance, where the fog hid them anyway), their simplified images are saved between games so joining a world no longer stutters for several seconds, and 3D birds and their images take less work to draw, under shaders too. (#356)

#### Fixed
- Fixed birds showing through the far terrain's hills when distant players, mobs and entities were all turned off. (With Voxy, Distant Horizons or Lodistance.) (#356)
- Fixed birds only finding water, trees, fields and coasts around you: they now find them on Voxy's and Distant Horizons' terrain past your render distance, so flocks and seabirds settle across the whole landscape. (#355)
- Fixed copies of distant mobs staying hidden for several seconds as you come back near them: the copy now hurries to where the real mob stands, so the real one takes over sooner and without jumping, and the copy of a mob no longer there disappears within a second. (#346)
- Fixed mobs vanishing for good on servers that send mobs only within a few dozen blocks: the mobs you walk away from now stay in the distance, not only when you moved away quickly. (#346)
- Fixed small mobs such as chickens, cats and wolves disappearing for a few blocks before Living Horizon took over, with *Entity Distance* below 100%. (#346)
- More bug fixes and improvements.

#### Compatibility
- **Fresh Animations**: Fixed offline players looking like flying bots or sinking into the ground as they walk with its player model; they now sit properly on cushions and carpets. (#348)

## 0.17.0 — 2026-11-20

A smoother game with thousands of distant mobs, no more regular hitches, and an option to hide mobs underground.

### Server

#### Compatibility
- **Minecraft Comes Alive**: The server now shares the look each player chose in it once they log off, so players with the mod see offline players as Minecraft Comes Alive draws them, even those who left before they joined. (#341)

### Client

#### Added
- Added the in-game changelog in every language Living Horizon is translated into, instead of only English and French. It follows the game's language, and shows English for any other. (#340)
- Added a `hiddenMobs` list to `config/livinghorizon.json` of the mobs never shown in the distance, by id (`"minecraft:pig"`) or for a whole mod (`"cobblemon:*"`), so modpacks can share their choices in one short list; mobs set to *Hidden* in *Mobs & Entities...* are added to it. (#292)
- Added *Hide Underground Mobs*, off by default, which stops drawing distant mobs in caves, mines and cellars, lightening the game and leaving *Max Mobs* to those on the surface. A key, unbound by default, turns it on and off in game; the Nether and the End are never affected. (#90)

#### Changed
- The mobs Living Horizon remembers and the offline players are now saved in the background, instead of making the game hitch once a minute or as players log off.
- Hiding distant mobs behind the far terrain now only works on the part of the screen where they stand, for a little more performance, mostly at high resolutions. (Minecraft 1.21.9 and later, with Voxy and shaders, Distant Horizons or Lodistance.) (#199)
- Opening a world or joining a server where Living Horizon remembers many mobs no longer freezes the game for a moment: they appear as soon as they are read. (#335)
- A minecart still moving when it leaves your view now carries on along its rails, as far as the game would keep it running, instead of stopping where you last saw it; this applies to minecarts turned on in *Mobs & Entities...*. (#120)
- Monsters from other mods that versions before 0.13 hid by default are now shown in the distance like every other mob; if you had turned some off yourself, hide them again in *Mobs & Entities...*. (#292)
- Joining a server no longer freezes the game for a moment when many distant mobs or offline players are to be shown: they appear over the first few seconds.
- Teleporting, changing dimension or flying fast with an elytra no longer makes the game hitch while Living Horizon remembers the many mobs you leave behind.
- With thousands of distant mobs in view, guessed mobs included, Living Horizon now spends about half as much time on them every frame, and less to pick which ones to show and keep them moving; this matters most with a high *Max Mobs* or *Mob Render Distance*. (#323)

#### Fixed
- Fixed bats not flying away as you walk towards them, and flying birds and bats coming within reach of your hand, where you could stand among them and swing through them. (#41)
- Fixed a mob that died out of your sight coming back in the distance for a few seconds. (Single player.) (#323)
- Fixed the distant ender dragon gliding stiffly with its wings still: it now beats its wings, flies head first, bends its neck and tail as it turns and soars in wide circles like the real one, and always keeps its full model rather than a simplified image. (#337)
- Fixed distant mobs vanishing for good, or for part of the way as you walk back to them, after the player hosting a LAN world lowers their *Entity Distance*. (#283)
- Fixed distant mobs appearing in another dimension than the one you saw them in, such as squids floating in the Nether's air. (#344)
- Fixed mobs riding a boat or a minecart vanishing or walking off on their own in the distance: they now stay seated inside wherever it goes. (#120)
- Fixed an offline player you push over a ledge staying in the air at the edge instead of falling. (#338)
- Fixed offline players near you jumping back a few blocks to where they logged off when their skin or outfit appears: they carry on from where they stand, in their new look. (#338)
- Fixed other players online keeping their full model as long as the game shows them: they now become simplified images past the *Simplification Distance* or below the *Simplification Size*, as mobs do, with *Simplified Players* on, as it is by default. (#336)
- More bug fixes and improvements.

#### Compatibility
- **Ambient Birds**: Fixed its birds hanging frozen in the sky past your render distance: they now keep flying, wings spread. (#251)
- **Lycanites Mobs**: Fixed distant mobs such as the Jouste, the Krake or the Bobeko vanishing or showing through Voxy's or Distant Horizons' hills: they now appear as simplified images and hide properly behind the hills. (Forge, Minecraft 1.20.1.) (#255)
- **Mac and older graphics cards**: Fixed a crash about a second after joining a world; distant mobs still hide behind the far terrain there, and *Skip Hidden Mobs* keeps working. (#334)
- **Minecraft Comes Alive**: Fixed offline players shown in their plain skin instead of the villager or custom player model they chose; players who logged off before you joined need the mod on the server too. (#341)
- **Valkyrien Skies**: Fixed seats, vehicles and riders on a ship floating in the wrong place in the distance, away from their ship. (Minecraft 1.20.1.) (#255)

## 0.16.0 — 2026-11-05

Offline players come alive around you, and three more far-terrain mods are supported: Lodistance, Far View and Ecstatic.

### Client

#### Added
- Added pushing offline players out of your way by walking into them; they never push you back, as they only exist in your game.
- Added offline players fishing: near water, they can stop at the water's edge to fish for a while, only one at a time along the same stretch of shore.
- Added offline players taking shelter from the rain: some walk to stand under a roof or a tree they can reach and wait there until it stops, while the others carry on as usual.
- Added offline players gathering by the fire: in the evening, they stand in front of a campfire or a furnace they can reach, each in a spot of their own.
- Added offline players chatting: two close to each other can walk up to one another and chat for a while, face to face, never more than two at once and only one conversation in the same area.
- Added offline players looking back at you: they turn to look at you when you look at them from close by, and one facing you crouches when you do.

#### Changed
- Offline players now sleep in a bed they can reach, or stay on their feet, instead of lying down on the ground at night.
- The simplified images of tall boats and vehicles, such as Shippy Ships' sailing ships, are now sharper, and the tallest ones, like the galleon, get one too, instead of always being drawn as a full model, which is heavier on performance.
- Distant mobs and players now turn little by little to the angle their simplified image shows them at as they near the distance where it replaces them, instead of snapping round at the switch, so the change from the 3D model to the image is less noticeable.

#### Fixed
- Fixed offline players walking back to where they logged off or standing perfectly still once you walk away: they now keep strolling right where they are, and where there is no room for a stroll, they take a few steps, turn around or sit down for a while.
- More bug fixes and improvements.

#### Compatibility
- **Lodistance**: Added support for it. Distant mobs and players hide behind its far terrain like behind any hill and blend into its fog, and distant mobs walk on its ground, as with Voxy and Distant Horizons. (Minecraft 26.3, with OpenGL, without shaders.)
- **Far View**: Added support for it. Distant mobs now show and walk on its far terrain and hide behind its hills, instead of being hidden past the render distance, and mobs it draws as boxes between 128 blocks and the render distance are no longer shown twice on top of each other. (Forge and NeoForge, Minecraft 1.20.1 to 1.21.4.)
- **Ecstatic**: Added support for it. Distant mobs now appear on its terrain and walk on its ground instead of vanishing past the render distance, hide correctly behind its hills, stay visible in front of them, and blend into its fog. (NeoForge, Minecraft 1.21.1, single player; the fog without shaders.)
- **Shader packs**: Added lighting of simplified images by packs that read normal maps, such as Photon with *Normal Mapping* on: one side in the sun and the other in shade, like their 3D models, instead of looking flat and darker. These images take twice the video memory; the new *Shader Lighting* setting turns this off. (Minecraft 1.21.6 and later.)
- **NeoForge**: The builds for Minecraft 1.21.4 and 1.21.11 are now published as beta, so they show up on CurseForge and in launchers that hide alpha versions.
- **Forge**: Fixed aiming at an offline player showing nothing: it now shows their name and when they were last seen. (Forge, Minecraft 1.20.1 to 1.20.4.)
- **Bobby**: Fixed distant mobs disappearing just past the distance the server sends them, over the terrain Bobby keeps, and distant players stopping short as they walk out of that distance.
- **Shippy Ships**: Fixed the galleon vanishing as soon as it leaves the render distance: it now stays visible in the distance where you left it, like the mod's other ships.

## 0.15.0 — 2026-10-31

Guessed mobs fill the land nobody has explored yet, and the settings get typed values, a distance preview in the world and safer limits.

### Server

#### Added
- Added mobs in unexplored land: the server shows its players the mobs the world would place in regions nobody has explored yet, up to 512 blocks around each of them by default. They are guessed from the seed and may differ, or be gone, once you get there; turn it off or change its range in the server settings.
- Added seed sharing, off by default: the server can share the world seed with players who have the mod, so their game can guess mobs anywhere by itself, through a spyglass or with *Guess Nearby Mobs*. Knowing the seed reveals everything about the world.

#### Changed
- The server now shares which players are flying with an elytra, so they are shown gliding at long range.

### Client

#### Added
- Introducing guessed mobs! Regions nobody has explored yet are no longer empty: Living Horizon guesses from the seed which mobs the world would place there, as far as *Mob Render Distance* reaches. Only a guess, they may differ or be gone once you get there. In single player and on servers with the mod; *Show Guessed Mobs* hides them.
- Added guessed mobs through a spyglass: it shows the guessed mobs of unexplored areas wherever you aim, however far. On a server, the server must share its seed.
- Added the *Guess Nearby Mobs* button, which shows the guessed mobs up to 1,024 chunks around you at once and keeps them for your next sessions. On a server, the server must share its seed.
- Added shortcuts in the mod's settings to Modrinth, CurseForge, Nexus Mods and the official website, alongside Discord.
- Added typed values: sliders that end in *Unlimited* (maximum counts and render distances) accept a value typed on the keyboard, even beyond their last step, and Sodium's page shows it too. Right-click a slider to enter an exact value; the arrow keys move each slider step by step.
- Added a distance preview: hovering or changing a distance setting shows its limit directly in the world, behind the menu.

#### Changed
- *Simplification Distance* can now be turned off: mobs, entities, players and birds then only become simplified images once they look small enough on screen.
- *Max Mobs* now goes up to 4,000 before *Unlimited*.
- *Unlimited* now sits at the right end of the render distance sliders, after 4,000 blocks, instead of the left, so they read from the shortest to the longest distance.
- The game now asks for confirmation before setting a number of mobs, entities or offline players, or a render distance, to *Unlimited*, which can sharply lower the frame rate or even crash the game. On Sodium's page, the question comes with *Apply*.
- No setting is unlimited by default any more: *Player Render Distance*, *Animation Distance* and *Entity Render Distance* stop at 4,000 blocks, the *High* and *Ultra* presets show at most 1,500 and 3,000 mobs, *Ultra* up to 2,048 blocks, and settings left on the old defaults move to the new ones.
- Distant players flying with an elytra are now shown with their wings spread in a real flying pose, instead of running upright in the air.
- Simplified images of mobs are no longer rebuilt when a resource pack is turned off and back on, and loading resources no longer freezes the game while they are looked up.
- Very large mobs now keep their full 3D model while they still look large on screen, instead of turning into a blocky simplified image.

#### Fixed
- Fixed distant mobs, guessed ones included, hidden on the far terrain as if nothing were under them: for a while after a world opens, among thousands of guessed mobs, or when Voxy or Distant Horizons is slow to answer.
- Fixed a player who logged off in the middle of the water losing their boat once you move away: they keep it near or far, and the next time you play.
- Fixed a player who logged off in the air, gliding with an elytra or falling, going back up there once you move away: they rest on the ground under them, and with Voxy or Distant Horizons even before you come near.
- Fixed distant mobs past the *Animation Distance*, or smaller than the *Min. Animated Size*, sliding back and forth with their legs still and trembling: they stand where they are, and walk on from where they stopped once close enough again.
- More bug fixes and improvements.

#### Compatibility
- **Distant Horizons**: Fixed distant mobs standing out sharply against its fogged landscape: they now get the same fog as its terrain and fade with it. (Without shaders.)
- **Ice and Fire**: Dragons, amphitheres and hippogryphs now have simplified images seen from below and from above, like phantoms and planes, so they look right flying overhead or seen from above. Fixed distant dragons pictured as a close-up of their legs or a wing: they now have whole images at their real size, dragons of different ages no longer share one, and sea serpents keep their 3D model instead of a cut-off image.

## 0.14.0 — 2026-10-29

Boats, vehicles and mannequins get settings and simplified images of their own, and the changelog is now in the game.

### Client

#### Added
- Added vehicles from other mods, such as Immersive Aircraft's planes: they now stay visible past the render distance where they were left, like boats. Vehicles you ride without steering, such as minecarts, are off by default and can be turned on in *Mobs & Entities...*.
- Added settings of their own for boats, vehicles and mannequins, separate from mobs: whether they are shown, how many and how far. Their render distance is unlimited by default.
- Added separate simplification for mobs and entities: *Simplified Entities* is now two options, *Simplified Mobs* and *Simplified Entities*. Boats, vehicles and mannequins can now become simplified images in the distance too, also seen from above or below; *Simplified Players* is now independent, and the pictures screen is now *Picture Preview...*, with a tab for entities.
- Added an in-game changelog: a new button in the mod's settings, also on Sodium's page, shows what changed in each version without leaving the game.

#### Changed
- Joining a server without Living Horizon, or with a version too old or too new, now shows a chat message saying distant players will not be shown there. It does not appear if *Show Players* is off.
- The *Mobs & Entities...* screen now splits mobs and other entities into two tabs; boats and vehicles there are simply shown or hidden.
- Showing or hiding a type in *Mobs & Entities...* now takes effect at once in the world behind the menu, without closing it.
- The *Distant Mobs & Entities* settings are now split into three parts: *General*, *Mobs* and *Entities*.
- With *Simplified Players*, a distant player in a boat, a minecart or a plane, or on a happy ghast, is now shown correctly from above and below, instead of always side-on.
- A player who logs off mid-flight now stays in the air in their plane, which hovers or circles depending on whether it was still or moving.
- The *Picture Preview* screen now shows where each picture comes from (shared, reused from an earlier session, new, or not saved), and when and in which world it was made.
- Cats, wolves and parrots told to sit now stay seated in the distance, instead of getting up and wandering off.

#### Fixed
- Fixed a crash when opening *Mobs & Entities...* from the title screen. (Minecraft 26.x.)
- Fixed distant vehicles and mobs from some mods, such as Immersive Aircraft's planes, turning black for a moment as you approach.
- Fixed the mount or vehicle of a distant player, such as a modded plane, appearing a second time beside them.
- More bug fixes and improvements.

## 0.13.0 — 2026-10-28

Every mob now lives on the horizon by default, phantoms and ghasts fly there, and the game runs smoother with distant mobs.

### Client

#### Changed
- Living Horizon now works out in the background where distant mobs and offline players can walk, without slowing the game down.
- Distant phantoms now circle in the sky and ghasts drift slowly, instead of hanging motionless in the air.
- As simplified images, phantoms and ghasts are now shown from below and above too, like birds, not only from the side.
- The game no longer wastes time on each distant mob every frame. (Vulkan on Minecraft 26.2 and later, Distant Horizons on Minecraft 26.3.)
- Monsters, bats, fish and all other mobs are now shown in the distance by default and roam like animals; endermen, for instance, stay visible across the End. Mobs you had hidden stay hidden.

#### Fixed
- Fixed the buttons at the bottom of *Distant Mobs & Entities* overlapping; *Restore Defaults* is back to the left of *Done*. (Minecraft 1.20.1.)
- More bug fixes and improvements.

#### Compatibility
- **Voxy and Distant Horizons**: The game waits less on the graphics driver each frame when distant mobs are shown on their terrain. The gain is largest on NVIDIA cards with *Threaded optimization* on.
- **Distant Horizons**: Fixed the game freezing for good when you go through a portal or leave a world.

## 0.12.1 — 2026-10-27

### Client

#### Fixed
- Fixed `/livinghorizon benchmark` being offered to players: it is only meant for testing the mod.
- More bug fixes and improvements.

## 0.12.0 — 2026-10-23

Server owners now choose what Living Horizon shares, and distant crowds cost far less with the new *Simplification Size*.

### Server

#### Added
- Added server settings: choose what Living Horizon shares (online players, offline players and mobs), up to what distance, only between teammates if you wish, and which players or dimensions are never shared. They live in `config/livinghorizon-server.json` and apply within seconds, without a restart.

#### Fixed
- Fixed players in spectator mode or under invisibility being visible to others in the distance, and where they logged off.

#### Compatibility
- **Forge**: Fixed players with the mod being kicked from a Forge server that has it too, with the message "mismatched mod channel list". (Forge 1.20.2 and later.)

### Client

#### Added
- Added a Discord button in the mod's settings, also on Sodium's page, to join Living Horizon's Discord in one click and ask a question or report a problem.
- Added the Living Horizon version to the settings screens and the debug panel, handy to include in a bug report.
- Added *Simplification Size*: distant mobs, players and birds become simplified images as soon as they look smaller than a set size on screen (10 pixels by default), even before the *Simplification Distance*. Whatever is barely visible becomes much cheaper to draw.

#### Changed
- *Skip Hidden Mobs* costs much less with many distant mobs and players on screen, and Living Horizon does less work behind the scenes.
- The Fabric, Quilt and NeoForge builds for Minecraft 1.21 and 1.21.1 are now published as beta, so they show up on CurseForge and in launchers that hide alpha versions.
- Distant mobs, players and birds now ask the game for much less memory each frame, which reduces stutters.
- Birds behind you or too small to be seen are no longer drawn.

#### Fixed
- Fixed distant mobs floating in the void, drawn where no terrain was visible under them yet, whether the game's, Voxy's or Distant Horizons'.
- More bug fixes and improvements.

#### Compatibility
- **Forge**: Fixed single player worlds closing as soon as they open with the message "mismatched mod channel list". (Forge 1.20.2 and later.)
- **Distant Horizons**: Fixed distant mobs disappearing or stopping walking on its hills and mountains in single player.

## 0.11.0 — 2026-10-22

A benchmark to measure what the mod costs, and safer saves on both the server and the client.

### Server

#### Changed
- The server spends less time choosing which skins and mounts to send to each player, and sends long lists of offline players in several parts, instead of one message too large for the game.
- On a server running this version, players need it too to see distant players.

#### Fixed
- Fixed `livinghorizon-positions.dat` being overwritten when the server cannot read it: it is now kept as `livinghorizon-positions.dat.bad` and the console reports it.

### Client

#### Added
- Added the `/livinghorizon benchmark` command: it measures what each part of the mod costs in your world and produces a report to attach to a bug report.
- Added `/livinghorizon benchmark world`: it creates a test world that is always the same, filled with mobs and offline players, so measurements compare from one run to the next. Your own world is left untouched.
- Added *Max Offline*: it limits how many offline players are shown at once, nearest first (256 by default). The others reappear as you get closer.

#### Changed
- When the mod on the server is too old or too new for yours, the log now says which one to update, instead of claiming the server does not have the mod.
- Offline players cost less to show in the distance, and those hidden behind hills are no longer drawn.

#### Fixed
- Fixed offline players shown beyond the *Player Render Distance*.
- Fixed distant mannequins turning into Alex instead of keeping the skin they wear up close, a player's or a resource pack's. (Minecraft 1.21.9 and later.)
- Fixed the capes of distant mannequins sticking up in the air instead of hanging down as they do up close. (Minecraft 1.21.9 and later.)
- Fixed a mistake made while editing `livinghorizon.json` by hand wiping the file: it is now kept as `livinghorizon.json.bad` and the log reports it.
- Fixed the files of remembered mobs (those Living Horizon keeps showing in the distance) and offline players being damaged if the game closes during a save. A damaged file is kept as `.bad` instead of being emptied.
- Fixed the game stuttering when joining a server with many offline players.
- Fixed a damaged saved simplified image making the game run out of memory: it is now simply rebuilt.
- Fixed online and offline players in a modded dimension such as the Aether being shown in another, such as the Twilight Forest. On a server, the server needs this version too.
- More bug fixes and improvements.

#### Compatibility
- **Photon and Distant Horizons**: Fixed water revealing its bare, shadowed bed with *Hide Behind Far Terrain* on whenever a distant mob or player is in view. (Minecraft 26.3.)
- **Oculus**: Fixed distant mobs disappearing behind Distant Horizons' terrain with a shader pack, worse as the render distance increased. (Forge.)
- **Entity Culling**: Fixed distant mobs and players shaking their heads very fast, with Entity Culling alone or with Chloride.
- **Voxy**: Fixed distant mobs on its terrain fading to the fog colour beyond a certain distance; they now get the same fog as the landscape around them. (Without shaders.)

## 0.10.0 — 2026-10-20

Introducing Living Horizon on servers: every player, every mob and every offline player shared at any distance.

### Server

#### Added
- Introducing Living Horizon on servers! Put the jar in the server's `mods` folder (Fabric, Quilt, NeoForge or Forge, plus the Fabric API on Fabric and Quilt). No setup is needed, and it replaces the data pack.
- Added real-time player sharing: the server sends the position of every player five times a second to the players who have the mod, with their skin, armour, held items and mount.
- Added mob sharing: the server sends the mobs within 2,048 blocks of each player, even ones that player has never met (animals, villagers, golems, allays and boats), with their saddle, harness, armour or chest.
- Added offline player sharing: the server remembers where each player logged off, their appearance, their mount and when they left, and passes it on to everyone, including players who join later.
- Added the players from before the install: on first start, the server finds the players the world already knew and shows them as offline players where they left, with their gear.
- Added saving with the world: everything is kept in `livinghorizon-positions.dat`, in the world folder. A mob is forgotten when its chunk loads and it is no longer there.
- Added LAN worlds: a world opened to LAN shares everything through the host's game, with nothing else to install.
- Players without the mod can still join; the server simply sends them nothing.
- Keep the mod up to date on both the server and the players' games: a game that cannot understand the server's messages ignores them.
- Privacy: the server shares every player's position with all the players who have the mod, at any distance. Make sure to let your players know.
- The data pack is no longer used: remove it from the world's `datapacks` folder. Coordinates no longer go through the scoreboard, so they no longer show in scores or in the sidebar.

#### Fixed
- Fixed the players still in a server or a LAN world vanishing when it closes: they now stay where they were as offline players.

### Client

#### Added
- Added every player at any distance: on a server with the mod, you now see all the other players, wherever they are, with their skin, armour, held items and mount.
- Added mobs you have never met: on a server with the mod, distant mobs appear right away, even ones you have never been near, with their saddle, harness, armour or chest.
- Added offline players as you join: you see them where they left, with their appearance and their mount, even if they left before you arrived.
- Added offline players in single player: those of your world appear as soon as you open it, including those from before the mod was installed.
- Distant mobs and offline players now appear as soon as you join, not a few seconds later.
- You can still join servers without the mod: only the mobs you have already met are shown there, with no distant players, and the log mentions it once.

#### Changed
- Distant players are now placed only from the positions the server shares. The locator bar estimate is gone, along with the *Lost Player Time* setting.

#### Fixed
- Fixed a distant player riding a happy ghast having a second ghast beside them, and one already riding when you joined floating in mid-air.
- Fixed a happy ghast reappearing where it was first ridden and flying back once its distant rider gets off: it now stays where it was left.
- Fixed a distant player who changes skin keeping the old one in the distance.
- Fixed a player who logs off in a boat sitting sideways instead of facing the same way as the boat.
- Fixed a distant player riding a horse sinking into it or sitting on its rump, as a full model or as a simplified image.
- Fixed a player who logs off on a horse leaving a copy of the horse beside the one they sit on.
- More bug fixes and improvements.

#### Compatibility
- **Mod Menu**: Fixed the Website and Issues buttons on the mod's page being greyed out. (Fabric.)

## 0.9.0 — 2026-10-19

### Fixed
- Fixed players who logged off while swimming left standing in the water: they now wait on the nearest shore, or row a boat if the shore is more than 10 blocks away.
- Fixed water turning clear around offline players rowing a boat with a shader pack such as Photon, and disappearing in a large square around distant boats.
- Fixed offline players rowing a boat in the distance appearing to stand without it while their simplified image is being made.
- More bug fixes and improvements.

## 0.8.0 — 2026-10-18

Offline players ride their mounts, distant players get a setting of their own, and Living Horizon now speaks 12 more languages.

### Added
- Added *Simplified Players*, a setting to keep distant players as full 3D models while distant mobs still become simplified images.
- Added 12 languages: German, Spanish, Italian, Brazilian Portuguese, Polish, Turkish, Russian, Ukrainian, Simplified and Traditional Chinese, Japanese and Korean.
- Added mounts for offline players: a player who logged off on a horse, in a boat or on a happy ghast keeps riding it around where they left.
- Added video memory control: the *Simplified Entities...* screen shows how much video memory the images of mobs and players use, and two new settings set a limit for each.

### Changed
- Every setting now has a clearer name and description, in the style of Minecraft's own options, and distance sliders use the full width of the screen.
- Offline players now walk a small loop around where they left, and in the distance become simplified images like online players, whether standing, sitting, lying down or in bed.
- In the distance, a player riding a horse, a boat, a minecart or any other mount now forms a single simplified image with it, much lighter than two full models.
- Beyond about a hundred distant players, the extra ones now become simplified images too instead of staying full models.

### Fixed
- Fixed distant mobs showing through hills, including Voxy's and Distant Horizons', after the game window is resized.
- More bug fixes and improvements.

### Compatibility
- **Sodium**: Added Living Horizon's settings to Sodium's *Video Settings*, on their own pages. (Sodium 0.8 and later.)
- **Distant Horizons**: Fixed distant players, offline players and slimes disappearing under its terrain. (Minecraft 26.1 and later.)
- **Distant Horizons**: Fixed its terrain cutting into mobs and players standing in front of it. (Minecraft 26.1 and later.)
- **Distant Horizons**: Fixed distant mobs flickering and its terrain wavering in front of them with every step when view bobbing is on. (Minecraft 26.1 and later.)

## 0.7.0 — 2026-10-17

Offline players come to life around where they left, and birds become small 3D models.

### Added
- Introducing living offline players! They stroll, sit, look at chests and workstations, go to bed at night and raise their shield when hit or when monsters come near; they always stay on the ground, falling if you break the block under them and climbing back up if you bury them.
- Added an *(offline)* tag after offline players' names, and looking at one up close tells you when they were last seen. Their names, or the offline players themselves, can be hidden in the settings.
- Added 3D birds: small models like Minecraft's mobs that flap their wings, stand on their legs when perched and become simplified images in the distance. The *Bird Style* setting brings back the old 2D birds.
- Hmm… I thought I saw something in the sky. 😉

### Changed
- Distant slimes, magma cubes and rabbits now move by hopping instead of sliding; slimes squash when they land, and chickens flap their wings when stepping down a block.
- Ducks now fly off together as you approach and land farther along the water, instead of leaving for good.

### Fixed
- Fixed distant mobs seen through a spyglass freezing: they now count at their zoomed size for *Min. Animated Size* and keep walking when they look big.
- Fixed distant mobs turning on the spot as a world opens, instead of walking and grazing from the start.
- Fixed tits, robins and ducks darting back and forth, floating in the air, standing inside leaves or swimming on dry land. Ducks now swim around their pond instead of appearing right next to you only to fly away, and robins and tits hop more and fly off less.
- More bug fixes and improvements.

### Compatibility
- **Forge, NeoForge and Quilt**: Fixed the wrong license shown for Living Horizon in the mod list.

## 0.6.0 — 2026-10-15

Simplified images of distant mobs are now kept from one session to the next, and Living Horizon gets a new icon.

### Added
- Added saving of the simplified images of distant mobs to disk, reused from one session to the next; they are only rebuilt after a change of resource packs, mods or game version.

### Changed
- Living Horizon has a new pixel-art icon: Steve in the foreground, surrounded by mobs, villagers, players and birds all the way to the mountains.
- In single player, distant mobs much less often teleport or rush to another spot when you come back: they follow the real mobs as long as the game keeps moving them, and disappear when those die.

### Fixed
- Fixed two mobs with the same name, such as villagers in different outfits, flickering by swapping places in the *Simplified Entities* screen.
- Fixed thin dark lines and black specks along the top or bottom edge of distant mobs' simplified images, and long mobs such as horses and sniffers cut off at the muzzle or tail.
- Fixed the game slowing down with simplified images: the same mobs are no longer redrawn over and over, and mobs that look alike share a single image.
- More bug fixes and improvements.

### Compatibility
- **GeckoLib**: Fixed a world crashing a few seconds after loading once a mob from a GeckoLib mod had been seen in the distance. These mobs are not shown in the distance yet. (Minecraft 1.21.2 to 1.21.8.)

## 0.5.0 — 2026-10-13

Simplified images of very distant mobs and players come to Minecraft 1.20.1 to 1.21.8.

### Added
- Added *Simplified Entities* on these versions too: very distant mobs and players can be shown as simplified images, which takes a lot of work off your computer. (Minecraft 1.20.1 to 1.21.8.)

### Fixed
- Fixed a crash when opening the *Simplified Entities* screen. (Minecraft 1.21.8 and earlier.)
- Fixed mobs already around you when you joined a world missing from the horizon, where only the ones you met afterwards appeared.
- More bug fixes and improvements.

### Compatibility
- **Forge**: Fixed a crash on startup with the mod installed. (Minecraft 1.20.1 to 1.20.4.)

## 0.4.2 — 2026-10-12

### Fixed
- Fixed a mob that moves beyond your render distance disappearing for a moment or turning to face another way.
- More bug fixes and improvements.

### Compatibility
- **Voxy and Distant Horizons**: Fixed a villager's clothes, a held item or a slime's outer layer showing through their hills while the rest of the mob is hidden. (Minecraft 1.21.9 and later, with Distant Horizons, or with Voxy and shaders.)

## 0.4.1 — 2026-10-11

### Compatibility
- **Shader packs**: Fixed distant mobs shown as simplified images being too dark with Iris shader packs such as Photon or Complementary; they are now lit by the sun like full models.
- **Photon with Voxy**: Fixed distant mobs showing the shadow of the terrain behind them; Voxy's water looks as it should again.
- **Voxy and Distant Horizons**: Fixed distant mobs showing through their hills. (Minecraft 26.1; Minecraft 26.2 and later with shaders, including older Iris versions; Minecraft 26.3 with Iris installed.)
- **Voxy**: Fixed support for Voxy 0.2.18: distant mobs stand on its terrain again and no longer show through its hills.
- **Distant Horizons**: Fixed distant mobs hidden by hills that are not in front of them. (With Photon's TAAU upscaling.)

## 0.4.0 — 2026-10-10

Quality presets, animation settings and an automatic first scan make the horizon easier to set up and alive from the start.

### Added
- Added an automatic first scan: the first time you enter a single player world, Living Horizon looks for the mobs within 32 chunks right away, so the horizon is alive from the start. The scan radius is now set in chunks, like the render distance.
- Added two animation sliders that stop animating distant mobs that are too small on screen or too far away, to improve performance.
- Added quality presets: Low, Normal, High and Ultra set in one click how many distant mobs and birds you see, and how far. High and Ultra are meant for powerful computers.

### Fixed
- Fixed distant mobs turning black for a moment without shaders, mostly while flying.
- More bug fixes and improvements.

## 0.3.2 — 2026-10-09

### Compatibility
- **Voxy and Photon**: Fixed distant mobs hidden by the wrong hills with Photon's TAAU upscaling.

## 0.3.1 — 2026-10-08

### Compatibility
- **Voxy and Distant Horizons**: Fixed distant mobs showing through their hills instead of hiding behind them, as on newer versions. (Minecraft 1.20 to 1.21.4.)
- **Distant Horizons**: Added support for Distant Horizons 2.3 and later, not only the latest version.

## 0.3.0 — 2026-10-07

Distant mobs now hide behind hills with the game's Vulkan renderer too.

### Added
- Added Vulkan support: with the game's Vulkan renderer, distant mobs also hide behind hills, including Distant Horizons' terrain.

### Compatibility
- **Distant Horizons**: Fixed distant mobs fading into its terrain without shaders.
- **Distant Horizons**: Fixed the smears that appeared where the normal render distance ends.

## 0.2.0 — 2026-10-07

The first release of Living Horizon: mobs, players and birds keep living on the horizon past your render distance.

### Added
- Introducing distant mobs! Animals, villagers and golems stay alive on the horizon beyond your render distance, grazing and wandering around.
- Added distant players: other players keep walking in the distance, with their skin, armour and mount, and players who log off stay asleep where they left.
- Added birds: flocks, geese flying in a V, gulls over the coast and bats at night bring the sky to life.
- Added hiding of distant mobs behind hills: they are not drawn, which keeps the game running smoothly.
- Added simplified images of very distant mobs and players, much lighter to draw when there are many of them. Off by default.
- Added a scan of the surroundings: in single player, it reads the mobs of the chunks around you so they appear on the horizon right away, without having to meet them first.
- Added a settings screen: a *Living Horizon...* button in the Options menu opens the mod's settings with the world still visible behind them, and a button restores the defaults.
- Added a logo for Living Horizon in the mod list and the data pack list.

### Compatibility
- **Distant Horizons**: Added support for it, as well as Voxy.
- **Quilt, NeoForge and Forge**: Added support for them, from Minecraft 1.20 to 26.3.

