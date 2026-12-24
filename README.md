# Candy Rush

Candy Rush is a native Android 3D endless runner built with Kotlin, Jetpack Compose (Material 3), and OpenGL ES 3.0.

## Features

- **3D Endless Runner**: Swipe and drag controls to steer, hop, slide/duck, and ground-slam across 113 themed worlds and 707 playable stages, plus launch pads, wafer ramps, and bouncy cupcakes. A new best score opens the next level and moves you into it.
- **Night Worlds**: 21 night levels, plus picture levels such as Candy Runway, Burger Boulevard, Golden Coop Run, Gummy Bear Parade, Crystal Nest Circuit, Ice Cream Cloudland, Boba Lantern Lane, Marshmallow Meltdown, Crystal Cavern, Gingerbread Aurora, Neon Candy Arcade, Gummy Jungle, Churro Canyon, Pancake Hills, Cotton Candy Carnival, Candy Cove Boardwalk, Donut Factory and Patisserie City, Frost Crystal Grotto, Cloud Kingdom, Glowing Mushroom Grove, Rainbow Crystal Falls, Starlight Dreamland and Celestial Guardian Temple, all with their own sky, props, effects and banner art. Gingerbread Aurora is a snowy candy cane village under green aurora ribbons with glowing gingerbread cottages, snow pines, giant lollipops and falling snow. Neon Candy Arcade is a synthwave arcade with a glowing cyan and magenta grid floor, neon arcade cabinets, candy cane arches, wireframe mountains, arcade pads and neon lollipops. Gummy Jungle has green jelly side lanes around a red jelly center lane, jellybean borders, jungle trees hung with jellybeans, gummy bear statues, jello hills, spotted mushrooms, chocolate waterfalls and bouncy trampolines. Churro Canyon has a ridged churro stick track in a churro desert with a chocolate river, churro cacti and stars, waffle sandwich fences and cinnamon star cookies. Pancake Hills has golden pancake lanes in an autumn valley with syrup-dripping pancake stacks, butter cubes, blueberries, waffle fences and spatula gates. Cotton Candy Carnival has pink plank lanes above pastel cotton candy clouds with a ferris wheel, roller coasters, striped tents, candy swirl posts, fairy lights and cotton candy trees. Candy Cove Boardwalk is a pastel plank boardwalk over a turquoise sea with white rope fences, coral islands, rock arches, palms, jellyfish, striped swim rings, beach umbrellas and a red-white lighthouse. Donut Factory is an indoor chocolate factory with chocolate lanes, pink sprinkle borders, conveyor belts of donuts, pink icing mixing bowls, donut gears, icing tanks, glowing ovens, pipes, hanging lamps and roof trusses. Patisserie City is a pastel pastry street with cream and wafer lanes, striped pink and white rails, pastel townhouses, macaron towers, cream towers, waffle kiosks, teal street lamps and a cream-topped skyline. Frost Crystal Grotto is a night ice grotto under green and purple aurora with a blue snowflake ice track, crystal fences, snow pines, glowing lanterns, frozen waterfalls and crystal clusters. Cloud Kingdom is a bright sky realm with floating grass islands, waterfalls, rainbows, balloons, pastel cloud tiles and gold star posts. Glowing Mushroom Grove is a twilight forest with giant glowing mushrooms, lanterns, mossy log bridges, waterfalls and a stone tile track. Rainbow Crystal Falls has crystal islands with rainbow waterfalls, crystal spires and a gem mosaic track. Starlight Dreamland is a pastel night cloud kingdom with a huge crescent moon, cloud castles, star lamps, moon gates and lavender cloud tiles. Celestial Guardian Temple has golden floating temple ruins, winged stone cat guardians with glowing blue spirals, hanging lanterns, runes and gold-trimmed stone tiles.
- **Candy City Levels**: 3 daytime city levels with their own banner art. Sugar Boulevard has swirl lollipop trees, wafer candy buildings, traffic barriers, jellybean taxis and a few delivery vans. Sugar Metropolis has skyscrapers with glowing billboards, a peppermint Ferris wheel, tall delivery vans, neon sign gates and taxis. Candy Critter Kingdom (level 255, from the Candy City Dash critter city) has critter towers with cat ears and a golden gummy bear statue, cotton-candy trees, hopping sidewalk critters, a candy monorail, a marshmallow blimp, and chocolate turtles, jawbreakers, gummy bears, neon sign gates, taxis and delivery vans as obstacles.
- **Rainbow Candy Levels**: Every 6th level is a Rainbow Candy level in the Rainbow Candy Parade biome. Its track lights cycle through the rainbow, jellybean trails become rainbow candy, bouncy cupcakes bounce higher with a rainbow frosting swirl, and landings throw rainbow sparkles.
- **14 Candy Power-Ups**: Magnet, Bubblegum Shield, 2x Sugar Fever, Gummy Bounce, Sugar Rush, Candy Rain, Mint Chill, plus Jawbreaker Crush (crush everything), Caramel Glide (slow, floating fall), 3x Sprinkle Fever (stacks with 2x), and Cane Combo Lock (keeps your combo streak from decaying), Taffy Turbo (1.6x speed), Candy Comet (1.45x speed, crushes everything), and Sugar Wings (glide high over the track; if the next level is unlocked, you fly into it when the wings run out).
- **Faster Rolling**: Higher starting speed, faster ramp-up, and a higher top speed, with the ball's visual spin tuned to match.
- **Bigger HUD**: Larger bouncing Titan One score, coin, distance, and multiplier lettering, a wider Candy Boost gauge, bigger power-up badges, and a larger pause button, so everything reads at a glance.
- **Shop & Character Lab**:
  - **Custom 3D Models**: Import `.glb`, `.gltf`, or `.obj` 3D models, attach custom PNG/JPG textures or recolor palettes, preview them live in 3D, and play as them in-game.
  - **Image-to-3D Creator**: Convert any image into a playable 3D character (`3D Cutout`, `Plush Orb`, or `Toy Block`).
  - **Play Now or Unlock Later**: Add creations immediately as playable characters or set Score Milestones / Gem costs to unlock them while playing.
  - **Puff Bros, Trails, World & Code**: 14+ Puff Bros skins, 7 particle trails, World sky/coin/gem themes, Plinko mini-game, and exported Three.js skin snippet viewer.
- **Procedural Audio & Persistence**: Synthesized `AudioTrack` sound effects, haptic feedback, and `DataStore` + local binary mesh/PNG persistence.

## Build the Android APK

```bash
./gradlew :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

The build signs with `debug.keystore` in the project root (alias `androiddebugkey`, password `android`). That file is git-ignored, so create it first if you don't have one:

```bash
keytool -genkeypair -v -keystore debug.keystore -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

## Release the APK

Pushing a `v*` tag runs `.github/workflows/release-apk.yml`. It builds the signed release APK from that tagged commit and publishes it to a GitHub Release, for example `CandyRush-v1.1.0.apk`:

```bash
git tag v1.1.0
git push origin v1.1.0
```

The workflow can also be started by hand from the Actions tab (`workflow_dispatch`), which uploads the APK as a workflow artifact without creating a Release.

## Rebuild the penguin model

The penguin came as a 1,000,000-triangle Draco-packed GLB at the top of the project (`penguin.glb`). The game needs a light model and a painted face, so two files are made from it:

- `app/src/main/assets/models/penguin.glb` — the light model (96,182 triangles)
- `app/src/main/assets/textures/penguin_base.png` — the base skin of the penguin

To make these files again, put `penguin.glb` in the project folder and run one command:

```bash
python3 tools/penguin_build.py
```

The tool needs Python 3 with Pillow and NumPy. It installs DracoPy itself when it is missing (one download on the first run), reads the Draco data, makes the model small, paints the face, the belly, the beak, the feet and the eyes, and writes the two files. The tool is offline after the first run. The texture is 512 px, because the game reads a model texture at 512 px.

If `penguin.glb` is not in the project folder, the tool stops with `STOP: penguin.glb is not in the project folder...` and changes nothing. The two game files stay as they are, so the app keeps the penguin you had. Put the file back and run the command again to update it.

The penguin is the one model with `onlyEyes = true` in `BuiltInCharacter` (`GameViewModel.kt`). With that flag, a skin or an image paints the whole body, cream face and belly included, and the game keeps only the dark eyes and the grey shine in them. Every other model keeps the rule it has always had, so this change does not touch them.

To check the penguin after a change:

```bash
python3 tools/eye_check.py --only-eyes --eyes-from app/src/main/assets/textures/penguin_base.png --skin gold
python3 tools/maker_skin_check.py --model app/src/main/assets/textures/penguin_base.png --only-eyes
python3 tools/skin_mode_render.py   # writes out/skin_modes_penguin.png
```

- **Design-Picture Worlds (1.4.45)**: 12 new playable biome themes built inside the levels from Solo's design pictures — Marigold Festival, Lantern Festival, Ice Castle, Toy Workshop, Holiday Train Station, Storybook Sky Library, Bamboo Forest, Desert Oasis, Autumn Maple Forest, Pirate Cove, Snowy Hills and Neon City Night — with 24 new stages (648-671), their own track/fog/rail colors, route-side 3D scenery and hazard families. Matching named stages (North Pole Express, Santa's Toy Workshop, Frost Castle Run, Lantern/Marigold festival routes, Toy Box Mayhem, Library of Lost Sweets, Fairy Tale Storybook, Neon Arcade City, Desert Treasure Run) now run in these worlds too. Saved level IDs are unchanged.

- **Food & Candy Worlds (1.4.45)**: 12 more playable food/candy biome themes inside the levels — Pizza Party, Sushi Roll, Taco Fiesta, Popcorn Movie Night, Bubble Gum Pop, Sour Candy Splash, Rock Candy Crystal, Jellybean Falls, Lollipop Lane, Caramel River, Pretzel Twist and Honeycomb Hive — with 24 new stages (672-695), themed track colors, route-side scenery and hazard families, distinct from the existing burger/donut/cupcake/ice-cream/chocolate/gummy/marshmallow/cotton-candy/gingerbread worlds.

- **Crystal Gummy Characters, Candy Crystals & Crystal Worlds (1.4.47)**: 10 original crystal-gummy playable characters in the shop (Amethyst Gummi, Ruby Razzle, Sapphire Minty, Emerald Limey, Citrine Sunny, Quartz Poppy, Aqua Fizz, Onyx Cola, Opal Swirl and Sugar Diamond), each a distinct translucent faceted 3D model with a glowing core, its own shard crown/hair, sparkles and a trait that attracts candy crystals and pays bonus gems for them. 12 original candy crystal collectible types (grape shard, lemon point, lime spike, mint prism, berry cluster, strawberry heart, soda geode, cola chunk, rainbow opal orb, sugar diamond star, vanilla moonstone crescent and the legendary prism sugarheart drop) spawn during runs with rarity-weighted odds, distinct 3D shapes/glow, gem+score rewards and a persistent collection shown in the shop. 4 new crystal worlds with 12 stages (696-707: Amethyst Geode Grotto, Prism Sugar Falls, Mint Emerald Hollow and Obsidian Cola Depths) built inside the playable levels — faceted crystal track with gem inlays, shard rails, geode arches with hanging gems and prism light, glowing side formations, crystal shard/gate hazards, drifting crystal motes and richer crystal collectible spawns. Saved level IDs and existing progression are unchanged.
- **More 3D Pets (1.4.46)**: 27 new original procedural 3D pets in the shop Pets tab — Ember Dragon, Prism Unicorn, Solar Phoenix, Moon Kitsune, Bubble Axolotl, Cocoa Capybara, Rusty Red Panda, Twilight Owl, Glow Jelly, Bolt Bot, Nebula Visitor, Mint Dino, Coral Seahorse, Crystal Golem, Toadstool Sprite, Honey Bee, Petal Butterfly, Lagoon Turtle, Pond Frog, Candy Cat, Biscuit Pup, Honey Bear, Cupcake Cutie, Gumball Globe, Jellybean Jumper, Swirl Lollipop and Toasty Marshmallow — each with its own body design (wings, horns, tails, ears and accessories), bobbing follow animation, spin-dash roll and an ability. 47 pets total.
- **Pet Companions (1.4.45)**: 20 pet buddies (including holiday/special puffles: Christmas, Halloween, Spring Bunny, Valentine, Lucky Clover, Fireworks, Birthday, Galaxy, Rainbow, Golden, Ice Crystal and Lava) with distinct 3D models (Puffle Pal free, Mallow Bunny, Penguin Pal, Crystal Creature, Galaxy Ram, Donut Buddy, Fluffy Friend, Pink Fluffy) in the shop Pets tab. The equipped pet follows beside the runner with its own bobbing animation and ears/horns/crest, and grants an ability (coin/spark bonus, magnet, bounce, shield chance or score bonus). Purchases use the shared shop transaction, so owned pets never double-charge.

## Credits

- **Penguin** 3D model: added by the project owner (`penguin.glb`, kept at the top of the project). Made small and painted by `tools/penguin_build.py`.
- **Sketch Puffle** 3D model (`app/src/main/assets/models/puffle_new.glb`, baked into `textures/puffle_new_atlas.png`) by [crisradeolun](https://sketchfab.com/crisradeolun), [source](https://sketchfab.com/3d-models/puffle-e25f72ebb8db4ae88c42150eb2534a29), licensed [CC-BY-4.0](http://creativecommons.org/licenses/by/4.0/). This work is based on "Puffle" (https://sketchfab.com/3d-models/puffle-e25f72ebb8db4ae88c42150eb2534a29) by crisradeolun (https://sketchfab.com/crisradeolun) licensed under CC-BY-4.0 (http://creativecommons.org/licenses/by/4.0/).
- **Puffle** 3D model (`app/src/main/assets/models/puffle.glb`) by [crisradeolun](https://sketchfab.com/crisradeolun), [source](https://sketchfab.com/3d-models/puffle-e25f72ebb8db4ae88c42150eb2534a29), licensed [CC-BY-4.0](http://creativecommons.org/licenses/by/4.0/). Built by `tools/puffle_build.py` from `puffle (1).glb` (kept at the top of the project): one mesh with one 512 atlas, the model's own UVs, a body island, an eye island and a grey square. The game characters are `Puffle` (`char_puffle4`, `models/puffle.glb`) and `Puffle 2` (`char_puffle6`, `models/puffle2.glb`), both with `hasEyes = true`. To build `puffle2.glb` again: `python3 tools/puffle_build.py --out app/src/main/assets/models/puffle2.glb --atlas out/puffle2_atlas.png --name "Puffle 2"`.


- **Prism Route Expansion**: 18 additional stages appended after the six weather routes, each mapped to a distinct existing biome palette so saved level IDs remain stable. New routes include Prism Pop Boulevard, Soda Pop Speedway, Velvet Truffle Gardens, Dragonfruit Sky Temple, Moon Jelly Lagoon and Grand Sugar Prism Finale.
- **Collectible Economy Pass**: coins now award 3 wallet units, common jellybeans award 1, and rare sugar sparks award 6 before active score/reward multipliers. Their score and boost-meter contributions are differentiated to make pickups more readable and rewarding.


## 3D World Art & Traversal Update

- **Shared 3D landmark set**: Prism Crystal Towers, animated Gummy Gear Orbits, and animated Rainbow Fountains are procedurally assembled from the game's lit 3D meshes and are mixed into all world themes. Their colors and variants rotate with the active level, so existing stages receive new silhouettes without changing their saved IDs.
- **Sugar Rails**: a glowing three-lane rail pickup gives a temporary 28% forward-speed surge and a combo reward.
- **Spring Coils**: a new spring booster launches the runner higher than a normal ramp and awards a dedicated combo callout.
- **Compatibility**: existing PAD, RAMP, and BOUNCY boosters remain unchanged; the new mechanics are added to later stage bands to avoid overwhelming early levels.
