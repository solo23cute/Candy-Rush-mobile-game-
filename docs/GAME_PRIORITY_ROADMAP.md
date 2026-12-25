# Candy Rush — Master Development Priority Roadmap

This is the single master checklist for the Candy Rush project. It preserves the existing game and its working content while tracking every requested gameplay, level-design, progression, visual, stability, testing and release task. Work through the priorities in order, keep unfinished items visible, and do not mark a feature complete until it is implemented and verified.

## Release planning

- **January 17, 2027:** first target for a complete feature milestone and candidate build. If visual parity, route depth, compatibility, or stability are not release-ready, do not force a rushed launch.
- **March 18, 2027:** official fallback/final release target, allowing time for art matching, real route gameplay, music/feel polish, and multi-version Android verification.
- A date is not a quality gate. Release only when the acceptance checks below pass and the owner approves publication.

## Active execution order — all roadmap work is a priority

The full roadmap below is approved as the active Candy Rush priority list. Nothing is being dropped; work is sequenced so foundational bugs are fixed before dependent features are expanded. Keep all sections active until their acceptance checks pass.

1. **P0 — Build and protect the current game:** fix the latest Kotlin compile failure in the responsive UI changes, rerun the full workflow, and keep the branch build green before stacking more changes.
2. **P1 — Core correctness and save-data protection:** finish shop transactions, robust save/persistence, unlock progression, run rewards, daily rewards and challenge claim logic. Protect player progress and verify recovery/restart behavior. Correct the seventh-day daily jackpot presentation and verify all reward states.
3. **P2 — Responsive UI, full-screen/device coverage and player feedback:** audit every screen, overlay, dialog, button, grid and reward card across small, tall, wide and large-font configurations, orientations, aspect ratios and display densities. Test full-screen/inset behavior on multiple Android devices and emulators. Fix clipping, overflow, inconsistent sizing, inaccessible controls and scroll behavior. Verify UI labels and displayed rewards match game state. Complete the gameplay HUD clarity checklist: non-overlapping score/multiplier/reward/status/control zones, responsive compact mode, safe bonus-callout placement, clear boost percentage and near-full feedback, multiplier-change feedback, accessible pause/sound controls and reduced-motion/flashing option.
4. **P3 — Movement, trails, character feel and gameplay fairness:** complete responsive movement and rolling animation variations; make ground trails follow the track, react to rolling/sliding/boosting/steering, and handle jumps, landings, slopes and surfaces correctly. Test obstacle spacing, reaction windows, collision fairness, collectible risk/reward and every route for avoidable or unavoidable failure patterns.
5. **P4 — Real level and route mechanics:** build actual branching paths, curves, twisting roads, hills, ramps, gaps, bridges, tunnels, caves, elevated routes, moving platforms, shortcuts and secret routes. Keep obstacles fair and candy collection rewarding on every route.
6. **P5 — Level identity and audio:** add level-specific environmental animations, unique music, gameplay sound effects, ambient audio, dynamic intensity and persistent independent music/effects settings.
7. **P6 — Stability and performance:** profile rendering, memory, frame pacing, long sessions, audio transitions and device compatibility; fix crashes, freezes and gameplay/visual regressions.
8. **P7 — Release readiness:** pass automated tests, install and playtest on Android devices/emulators, verify save/reward behavior and controls, then produce and verify the signed release APK and publish only after approval.

**Execution rule:** each change must be small enough to review and test. Run focused tests after each feature group and the full CI workflow at integration checkpoints. Do not call a feature finished based on code changes alone; require passing automated checks and runtime verification where applicable.

## Cross-cutting priorities — required across the entire roadmap

These three priorities apply to every relevant feature and remain active throughout development; they are not one-time tasks or optional polish.

1. **Gameplay fairness and balance testing:** test obstacle spacing, reaction time, collision boxes, lane/branch choices, jump and landing windows, moving-platform timing, candy placement, power-up duration and difficulty progression. Confirm that hazards are readable, routes are genuinely traversable, rewards are worth their risks and success does not depend on unfair or hidden timing. Add repeatable automated checks where practical and verify results through actual Android gameplay.
2. **Save-data protection and recovery:** protect currency, purchases, owned/equipped cosmetics, unlocked levels, scores/records, reward claims, daily streaks, settings and player progress. Make writes safe against app closure, crashes and interrupted updates; avoid duplicate reward grants or accidental resets; validate stored data and provide safe defaults/recovery for missing or invalid data. Test cold starts, forced stops, upgrades and interrupted save scenarios. Never silently overwrite valid progress with defaults.
3. **Full-screen and multi-device verification:** test full-screen layouts, system-bar insets, cutouts/notches, gesture/navigation areas, aspect ratios, portrait/landscape behavior where supported, display densities and larger text on a representative range of Android screen sizes. Check menus, HUD, gameplay, dialogs, shop, rewards and level selection for clipping, overlap, inaccessible controls and incorrect scaling. Record device/emulator coverage and fix regressions before release.
4. **Gameplay HUD clarity and usability:** keep score, multiplier/combo, currency/rewards, active power-ups, Candy Crush status, distance, Candy Boost, sound and pause controls readable and non-overlapping during live play. Keep the Candy Crush banner out of the multiplier and control zones; preserve dedicated touch targets for pause and sound; keep bonus callouts away from hazards and the player. Make the HUD responsive to small screens, cutouts, insets, aspect ratios and larger text, with a compact layout when space is limited. Add clear multiplier-increase feedback, a readable Candy Boost fill/percentage and near-full warning, and an option to reduce intense flashing/pulsing. Verify accessibility labels, contrast, tap areas, and automated overlap/layout checks across representative devices.

## 1. Preserve the game and complete the level content
- Preserve existing levels, mechanics, unlocks, shop items, player data and working assets while adding content.
- Keep all existing levels 275–294 intact; retain the added themed stages, including Lantern Festival Boulevard and Marigold Sugar Fiesta.
- Continue completing and checking the expanded level catalog so every listed level launches and has its intended design, objectives, hazards, pickups and rewards.
- Integrate the supplied Steam/theme-world artwork into actual level environments and level designs, not merely world banners or menu decoration.
- Give levels distinct combinations of environments, track layouts, hazards, collectible formations, set pieces and difficulty.
- Continue themed environments such as Rainbow Gummy Galaxy, Chocolate Volcano, Donut Dreamland, Cupcake Castle, Strawberry Paradise, Crystal Candy Kingdom, Midnight Candy City, Haunted Pumpkin Valley, Frozen Marshmallow Mountain, Rainbow Sky Highway, Lollipop Wonderland, Gummy Bear Kingdom, Radioactive Candy Wasteland, Pirate Candy Islands, Cosmic Sugar Nebula, Sakura Candy Garden, Royal Sugar Palace, Frozen Crystal Labyrinth, Candy Carnival Extreme and Celestial Candy Paradise.
- Keep festival-themed stages and their visual identity playable in the level itself.
- Acceptance: existing content remains intact; every new stage is selectable, playable, distinct and correctly themed.

## 2. Build the full playable track and route system
This is a major gameplay priority. These must be real track layouts and playable mechanics, not scenery-only effects.

### 2.1 Seven-lane movement and route choices
- Preserve the existing seven playable lane positions and make steering and lane changes responsive. Do not regress to a five-lane or three-lane layout.
- Build genuine route splits where the track branches into different paths and rejoins or continues into different areas.
- Let the player choose a path through readable junctions, with enough time and space to react.
- Give alternate paths different hazards, candy formations, risk/reward, shortcuts and destinations.
- Make route transitions affect the player's actual track position, collision checks, pickups and camera/rendering—not just the appearance of lane obstacles.
- Add secret paths and hidden collectible routes that can be discovered and reached through gameplay.
- Acceptance: both branches are traversable, choices are clear, and the player remains correctly aligned with the selected route.

### 2.2 Curved, twisting and multi-directional tracks
- Implement real curved track geometry, including left and right bends, winding sections, S-curves and twisting paths.
- Make player movement, camera framing, lane positions, obstacles and candy follow the track's local direction.
- Support transitions between straight and curved track sections without snapping or losing collision alignment.
- Acceptance: curves change the actual running path and all gameplay objects remain aligned with it.

### 2.3 Slopes, ramps, jumps and gaps
- Implement real uphill and downhill track geometry with player movement and camera response.
- Add ramps, launch points and jumps that follow the track surface.
- Add gaps in the track that require correctly timed jumps, with clear take-off and landing areas.
- Implement landing, fall/failure and recovery behavior consistently with the existing jump controls and collision system.
- Make elevated candy trails and airborne pickups reachable through the intended jump or ramp.
- Acceptance: slopes and gaps affect movement and collision; jumping at the right time succeeds and mistimed jumps have a clear gameplay result.

### 2.4 Bridges, tunnels, caves and elevated routes
- Build playable bridges, raised paths, underpasses, tunnels and cave routes.
- Make tunnel obstacles require the correct slide or lane choice; make cave sections have their own hazards and alternate paths.
- Add transitions between ground-level and elevated track sections while preserving player alignment and collision behavior.
- Ensure overhead clearance, bridge edges and cave hazards are represented in gameplay, not just scenery.
- Acceptance: each set piece changes what the player must do to survive and collect rewards.

### 2.5 Moving platforms and shortcuts
- Add moving platforms with predictable motion, safe landing windows and collision support.
- Allow players to jump onto, ride and leave platforms as part of a route.
- Add shortcuts, side paths and secret passages with intentional risk/reward.
- Acceptance: platforms can be reached and traversed using player controls, and shortcuts lead to real alternate track sections.

## 3.1 Procedural endless-runner level archetypes — active implementation

Build each stage from a rotating, deterministic mix of gameplay patterns so the level changes how the player steers, jumps, reads hazards and chooses rewards. These are original Candy Rush patterns inspired by broad endless-runner design conventions, not copies of another game's art or exact layouts.

- **Slalom runs:** alternating lane hazards with a readable zig-zag candy line.
- **Jump-arc runs:** low hazard lanes paired with elevated candy arcs and deliberate ramp opportunities.
- **Full-lane sweeps:** reward trails travel across the playable width and encourage planned lane changes.
- **Side-switch runs:** left/right hazard pressure alternates so players must read the next safe side.
- **Curved-weave runs:** candy and obstacle preferences shift through a controlled weaving sequence.
- **Double-dash runs:** alternating outer-lane pressure creates quick but readable route changes.
- **Center-reward runs:** central candy rewards are framed by outer-lane hazard pressure, preserving a meaningful risk/reward decision.

Implementation now includes a deterministic per-level/per-segment archetype profile, archetype-driven candy patterns and jump reward scaling, and preferred obstacle lanes with collision-safe fallback placement. Automated tests cover archetype variety, determinism, reward bounds and lane preference. These tests do not prove runtime fairness; actual playtesting must still confirm reaction windows, camera readability, collision alignment and reward reachability.

Acceptance: every archetype is represented across the level cycle; no archetype creates an unavoidable obstacle wall; all reward paths remain reachable with intended controls; and each level's sequence feels varied without losing a learnable rhythm.

## 3. Improve obstacle spacing, candy collection and core runner feel
- Keep obstacles from appearing too close together, especially at the start of a level or immediately after a route transition.
- Preserve fair reaction time and safe lanes while increasing difficulty gradually.
- Make collecting candy a central objective: place meaningful candy trails and formations along the route, including branch paths and bonus routes.
- Ensure collected candy increases the active run bonus/reward totals correctly and produces clear feedback.
- Balance obstacles against collectible placement so the player is not forced into unavoidable collisions to collect candy.
- Use varied obstacle patterns and combinations rather than repeating the same arrangement.
- Connect collision, steering, jump, slide, boost and collectible behavior to the same track coordinate/path system.
- Acceptance: the opening is fair, candy collection is rewarding, collision outcomes are consistent and difficulty ramps smoothly.

### Curved branch path integration — active implementation

- The runner now selects the nearest open branch lane when entering a junction and follows the same deterministic curved centerline used by the rendered route deck.
- Player world X remains the single coordinate consumed by obstacle/pickup collision checks, character rendering, terrain height sampling, and camera follow; no separate visual-only curve offset is applied.
- Touch steering is interpreted as a small route-local lateral offset while on a branch. Tilt steering remains route-local, and normal steering is rebased at the branch exit to avoid a snap.
- Unit coverage checks nearest-open-lane selection, blocked-lane exclusion, branch start/midpoint/end alignment, and bounded local steering.
- Runtime fairness, touch feel, branch entry transitions, and collision alignment require Android runtime playtesting. The current validation plan includes emulator coverage for Android API 28, 35 and 36, plus owner testing on physical devices.

## 4. Expand themed gameplay, power-ups and special encounters
- Finish and verify biome-themed power-ups and their actual gameplay effects, including Berry Bonus, Star Stomp, Marshmallow Float and Caramel Time.
- Ensure each power-up has clear activation, duration, feedback, interaction with hazards and correct reward behavior.
- Expand boss encounters, challenge sections, daily challenges, secret gem routes and special level objectives.
- Use distinct mechanics and combinations across themed levels so every level does not play the same.
- Add meaningful biome transitions and themed hazards, collectibles and set pieces.
- Acceptance: special encounters and power-ups are playable, balanced and tested rather than visual-only.

## 5. Trail, movement and animation feel
- Keep ground-based trail marks attached to the local track surface, including curves, slopes, raised edges, bridges and route transitions.
- Stamp visible directional ground imprints while the runner is in contact with the road; widen and lengthen the mark in response to sliding/rolling pressure, speed boosts and steering direction, then fade the imprint smoothly.
- Keep airborne trails floating while grounded trails follow the road profile; render flattened contact glows and surface streaks beneath the particle layer so gliding and rolling visibly affect the track itself.
- Add speed- and steering-aware particle drift, ground contact glow, surface streaks and subtle pulse.
- Tint ground effects with the active biome while preserving each trail's purchased palette.
- Keep bubbles, hearts and fireworks airborne rather than flattening them onto the road.
- Improve runner anticipation, steering/turning, jump take-off and landing, slide transitions, squash-and-stretch, boost effects and cosmetic animation timing.
- Ensure animations and effects do not obscure hazards, routes or pickups.
- Acceptance: trails and animations remain aligned and smooth across different track shapes and gameplay states.

## 6. Level-specific animation, movement, sound and music systems

### Player feel and musical welcome — experience target
- Make entering the game feel immediately joyful, energetic and welcoming: a short original musical intro, lively title/menu motion, candy sparkle/particle accents, responsive character greeting/idle animation and clear start feedback.
- Keep the intro skippable and quick; never trap returning players in a long cinematic or delay access to gameplay.
- Use an original upbeat, playful groove for the menu identity, then transition cleanly into each world's distinct musical palette. Aim for a fun, rhythm-forward feeling without copying an existing song or soundtrack.
- Match reference artwork in the actual rendered environment: composition, silhouette, palette, material response, lighting direction, shadow softness, atmospheric depth, scale and decorative density. Treat each approved reference as a visual acceptance target, not a loose mood-board suggestion.
- Capture real emulator screenshots from the same build being reviewed. Label concept/reference imagery separately; never present concept art as an in-game screenshot.
- Acceptance: menu entry feels lively but fast, audio can be independently muted/adjusted, visual review screenshots match the installed build, and all effects preserve performance and readability.
Make every level feel alive and give each stage its own movement style, environmental animation and audio identity. These are gameplay and presentation systems that must be integrated with the level theme and events, not just menu decoration.

### 6.1 Player movement and rolling animation library
- Create a reusable animation set with multiple distinct rolling variations: forward roll, side roll, shoulder roll, barrel roll, tumble, and recovery-to-run.
- Add contextual movement animations for running, turning, lane changes, jumping, flips, ramp launches, airborne poses, landings, sliding, crouching, stumbling, near-misses, boosts and power-up actions.
- Support animation transitions and combo chains so rolls, jumps, slides and landings blend smoothly without snapping or interrupting controls.
- Allow level hazards and special set pieces to trigger appropriate movement reactions while keeping the player in control.
- Make animation timing respond to movement speed, surface, jump height and gameplay state.
- Acceptance: every animation is readable, correctly timed, collision-safe and does not delay or block responsive controls.

### 6.2 Level-environment animations
- Give every level theme its own library of animated scenery, background elements, hazards and collectible effects.
- Examples include flowing and splashing chocolate, bubbling syrup, swinging candy decorations, rotating lollipops, bouncing gummies, drifting clouds, glowing crystals, moving stars, lanterns, falling blossoms, fireworks, snow, steam, sparks, waterfalls and animated festival lights.
- Animate interactive objects such as moving platforms, bridges, gates, obstacles, bonus objects and route indicators in sync with their gameplay behavior.
- Add level entrances, transitions, checkpoints, bonus areas, boss introductions and level-completion animations.
- Ensure animations communicate hazards, safe routes, jump timing and collectible opportunities without obscuring the track.
- Acceptance: each theme has distinct animation details, and interactive animations remain synchronized with collisions and player movement.

### 6.3 Unique music for every level
- Assign each individual level its own music track or clearly distinct musical theme; avoid one repeated soundtrack across the entire level catalog.
- Match instrumentation, tempo and mood to the level environment, such as playful, tropical, spooky, icy, cosmic, festival, racing or boss themes.
- Support seamless looping and smooth crossfades at level starts, level transitions and special sections.
- Add musical variations or intensity layers for speed increases, bonus routes, boss encounters, danger and final stretches.
- Keep music assets organized by level/theme with clear licensing/ownership and memory-conscious loading.
- Acceptance: starting different levels plays their assigned music, transitions do not click or abruptly cut, and missing optional tracks fall back safely.

### 6.4 Sound effects and environmental audio
- Add distinct sounds for running, rolling, jumping, landing, sliding, collisions, candy pickups, combo streaks, bonuses, power-ups, ramps, gaps, moving platforms, bridges, tunnels, caves, doors, switches, shortcuts, bosses and level completion.
- Add theme-specific ambience and environmental sounds, such as wind, water, bubbling, crackling, festival bells, fireworks, snow gusts and magical effects.
- Give important events clear audio feedback while preventing repeated effects from becoming noisy or overwhelming.
- Synchronize sound timing with animation frames, collisions, pickups and other gameplay events.
- Acceptance: every important action has consistent, correctly timed audio feedback, with no sounds firing for events that did not occur.

### 6.5 Dynamic audio, accessibility and performance
- Make music and sound respond to gameplay states such as speed, combos, danger, power-ups, selected branches, bonus areas and boss phases.
- Provide separate music and sound-effect volume controls, mute controls and settings that persist across restarts.
- Handle audio focus, pause/resume, app backgrounding, level reloads and rapid scene changes without overlapping tracks or stuck sounds.
- Pool/reuse audio resources where appropriate, preload only what is needed, and release or switch level assets safely to protect memory and frame rate.
- Ensure essential gameplay cues remain understandable with music muted and avoid relying on sound alone to communicate hazards.
- Acceptance: audio settings persist, playback transitions are clean, cues are accessible and the game remains stable during long sessions and level changes.

## 7. Shop purchase, cosmetics and equip verification
- Test every shop category: character skins, trails, sky/world styles, coin styles and gem styles.
- Verify the purchase cost is deducted exactly once; insufficient currency blocks a purchase; already-owned items are not charged again.
- Verify equipping an owned item updates the live game immediately.
- Check that skins preserve the character model's eyes and that custom/UV skins render correctly.
- Acceptance: every category passes purchase, equip, insufficient-funds and duplicate-purchase tests.

## 8. Save data, restart persistence and progression
- Verify owned items, equipped cosmetics, currency, best score, per-level records, unlocked levels and daily claim state persist after a cold restart.
- Verify score thresholds, lifetime-best behavior, multiple unlocks and level selection.
- Verify replaying an earlier level never removes later unlocks or overwrites better records incorrectly.
- Verify run rewards settle once and are not duplicated or lost.
- Acceptance: purchases, records, rewards and unlocks remain correct after closing and reopening the app.

## 9. Rewards, challenges and player feedback
- Verify reward screens, daily rewards, challenge rewards, level completion rewards and one-claim-per-day protection.
- Fix and verify the complete daily reward UI, especially the final day/jackpot card, claimable/claimed/locked states, reward labels and small-screen layout.
- Verify character reactions for purchases, unlocks, pickups, candy bonuses, damage, near misses, power-ups, boss encounters and level completion.
- Ensure reward totals and UI feedback match the actual gameplay events.
- Acceptance: rewards are granted once, feedback is clear and no UI state becomes stuck.

## 10. Graphics, environments and visual polish
- Audit every UI surface for responsive sizing across screen widths/heights, orientation, display density and larger text; prevent clipped content, off-screen buttons, cramped reward cards and inconsistent spacing.
- Improve level-specific environments, track materials, lighting, sky/world styles, scenery variety and transitions.
- Use supplied theme artwork as part of the playable level environment while preserving existing working assets.
- Make route branches, gaps, ramps, platforms, hazards and collectible trails visually readable.
- Keep visual effects performant and ensure important gameplay objects remain visible.
- Acceptance: each environment supports gameplay readability and looks distinct without replacing functional mechanics with decoration.

## 11. Performance, compatibility and stability
- Profile frame time, memory, texture uploads, particle counts, long-run stability and OpenGL errors.
- Reuse particle objects and avoid unnecessary per-frame allocations in hot update/render loops.
- Test transitions between themes, track shapes, branches, set pieces and long runs.
- Fix crashes, freezes, visual glitches, collision bugs and build errors.
- Acceptance: no recurring frame spikes, leaks, crashes or GL errors during extended play.

## 12. Automated tests and Android device testing
- Run unit tests and static gameplay checks after each significant change.
- Add/maintain tests for lane changes, branch selection, track curves, slopes, jumps, gap timing, landings, moving platforms, collisions, candy collection, power-up effects, shop transactions, persistence and progression.
- Build and install the APK on Android devices/emulators.
- Physically test controls, readability, route choices, collision fairness, shop flows, restart persistence, rewards, frame rate and long-run stability.
- Record and fix issues found during hands-on playtesting.
- Acceptance: automated checks pass and the game has been exercised in a real Android runtime; do not call a CI-only build a device playtest.

## 13. GitHub integration and signed APK release
- Keep implementation changes committed to the development branch and review the resulting diff.
- Run the complete GitHub Actions workflow and resolve any failing tests or build steps.
- Build the signed release APK, verify the release key/signature and versioned filename.
- Upload the APK artifact, prepare accurate release notes and publish the GitHub Release when the release workflow is approved and green.
- Merge/fast-forward the intended release commit to main only after the release checks pass.
- Acceptance: CI is green, the signed APK artifact is verified and downloadable, and the release commit is correctly published.

## Current implementation status and next actions
- Level-specific rolling/movement animations, animated environments, unique per-level music, sound effects and dynamic audio controls are now a dedicated roadmap priority; implementation and level-by-level verification remain outstanding.
- Seven-lane movement, branch-style lane patterns and collectible weaving are present; genuine separate branch-road geometry and route transitions remain to be implemented and tested.
- Tunnel slide hazards, cave lane blockers/alternate pickup trails and bridge ramp/elevated pickup set pieces have been added to the engine; their runtime behavior and collision integration still need verification.
- Obstacle spacing and candy reward collection have been adjusted; verify the full reward settlement and persistence flow.
- Themed power-up code has been added; verify its build and gameplay behavior.
- The expanded themed stage content has been added on the development branch; verify every stage and preserve all previous levels.
- True curved/twisting track geometry, physical slopes, timed gaps, complete jump/landing behavior, moving platforms and fully traversable branch routes remain outstanding.
- Trail rendering and movement polish remain on the roadmap and must be checked across the expanded track geometry.
- Emulator screenshot/smoke-test coverage is being added for API 28, 35 and 36; do not call it passed until artifacts and test reports are verified.
- Track commits and CI runs against the exact commit being tested.
- Latest known gameplay expansion commit: `40a7360bd36af9966a7aa3b4ff30ec2f2012f90b` (tunnel slides, cave lane hazards, bridge launch ramps).
- Do not mark any item complete solely because code was committed. Require successful tests/build and, for gameplay behavior, Android runtime verification.


## Design-picture and food/candy worlds (2026-12-24)

- [x] 12 design-picture biome themes (Marigold/Lantern Festival, Ice Castle, Toy Workshop, Holiday Train, Storybook Sky, Bamboo, Desert Oasis, Autumn Maple, Pirate Cove, Snowy Hills, Neon City) as playable in-level designs with 24 stages.
- [x] 12 food/candy biome themes (Pizza, Sushi, Taco, Popcorn Movie, Bubble Gum, Sour Candy, Rock Candy, Jellybean, Lollipop, Caramel, Pretzel, Honeycomb) as playable in-level designs with 24 stages.
- [ ] Remaining roadmap: real curved/sloped track geometry, timed gaps, separate branch roads, moving platforms/elevated shortcuts, per-level music, device playtest, signed APK release.

## Puffle Rush native worlds cross-port (2026-12-25)

- [x] Reverse audit against Puffle Rush v1.44 (752 levels, 92 level types, 188 realm biomes): every Candy Rush design was already represented in Puffle Rush (PR #133), and 104 Puffle-original designs had no Candy Rush counterpart.
- [x] Ported the 104 missing Puffle-native designs into Candy Rush as biome themes 117-220 (18 Puffle level types such as Spooky Wonderland, Lighthouse Beach, Mirror Dimension and Rainbow Waterpark, plus 86 Sprite Hollow realm designs such as Sugar Shores, Radioactive Wasteland, Spaghetti Skies and the food/fruit realm set), each keeping its own Puffle palette and identity, re-implemented in Candy Rush's theme system so the design dresses the inside of its levels — never world banners.
- [x] 8 stages per design = 832 new stages appended after stage 719 (indices 719-1550, ids lv720-lv1551); all existing stage ids, order, unlocks and saves untouched. New totals: 1,551 stages, 221 themes. Version 1.4.52 (code 55).
- [ ] Device playtest of the new Puffle worlds still outstanding; signed release not published (waits on Solo's release process).
