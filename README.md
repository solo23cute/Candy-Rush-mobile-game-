# Candy Rush

Candy Rush is a native Android 3D endless runner built with Kotlin, Jetpack Compose (Material 3), and OpenGL ES 3.0.

## Features

- **3D Endless Runner**: Swipe and drag controls to steer, hop, slide/duck, and ground-slam across 10 biomes and 150 unlockable levels, plus launch pads, wafer ramps, and bouncy cupcakes.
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

## Credits

- **Puffle** 3D model (`app/src/main/assets/models/puffle.glb`) by [crisradeolun](https://sketchfab.com/crisradeolun), [source](https://sketchfab.com/3d-models/puffle-e25f72ebb8db4ae88c42150eb2534a29), licensed [CC-BY-4.0](http://creativecommons.org/licenses/by/4.0/). Merged into a single mesh with one texture atlas for use in the game.
