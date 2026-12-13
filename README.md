# Candy Rush

Candy Rush is a native Android 3D endless runner built with Kotlin, Jetpack Compose (Material 3), and OpenGL ES 3.0.

## Features

- **3D Endless Runner**: Swipe and drag controls to steer, hop, slide/duck, and ground-slam across 9 biomes and 120 unlockable levels, plus launch pads, wafer ramps, and bouncy cupcakes.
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
