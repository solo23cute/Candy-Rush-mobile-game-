# Candy Rush — Next Priority Roadmap

This roadmap is ordered to protect the playable build first, then improve game feel and content.

## 1. Trail and movement feel
- Keep ground-based trail marks aligned to the local track height, including raised edges.
- Add speed- and steering-aware particle drift, soft contact glow, short surface streaks, and subtle pulse.
- Tint ground contact effects with the active biome while preserving each trail's purchased palette.
- Keep bubbles, hearts, and fireworks airborne; do not flatten floating cosmetics onto the road.
- Acceptance: trails remain attached to the road during steering, lane changes, jumps and theme transitions; no visible z-fighting or excessive particle buildup.

## 2. Shop purchase and equip verification
- Test every shop category: character skins, trails, sky/world styles, coin styles and gem styles.
- Verify purchase cost is deducted exactly once, insufficient currency blocks purchase, and already-owned items are not charged again.
- Verify equipping an owned item updates the live game immediately.
- Acceptance: all categories pass purchase, equip, insufficient-funds and duplicate-purchase tests.

## 3. Save and restart persistence
- Restart the app after buying and equipping items.
- Verify owned items, selected cosmetics, currency, best score, unlocked levels and daily claim state persist.
- Acceptance: no purchased item or progression is lost after a cold restart.

## 4. Level unlock progression
- Verify score thresholds, lifetime-best behavior, multiple unlocks and level selection.
- Verify replaying an earlier level does not erase later unlocks.
- Acceptance: unlocks are deterministic and persist after restart.

## 5. Rewards and game responses
- Verify reward screens, daily rewards, challenge rewards and one-claim-per-day protection.
- Verify character reactions for purchases, unlocks, pickups, damage, near misses and level completion.
- Acceptance: rewards are granted once, feedback matches the event, and no UI state becomes stuck.

## 6. Branching level routes and mechanics
- Add clear left/right route choices with distinct reward risk, readable route markers and safe spacing.
- Alternate bonus-heavy and safer collectible paths so choices remain meaningful.
- Expand themed stages with route-specific hazards, moving patterns, shortcut rewards and boss set pieces.
- Build the Wonderland, Clockwork Maze, Dragon Chase and Christmas stages as playable routes, not menu-only art.
- Acceptance: each branch is visually readable, both routes remain traversable, and the reward difference is intentional.

## 6. Animation polish
- Improve runner anticipation, jump take-off/landing, squash-and-stretch, turns, boost transitions and cosmetic animation timing.
- Keep effects readable without obscuring hazards or pickups.
- Acceptance: animations remain smooth and consistent at normal and reduced frame rates.

## 7. Performance and stability
- Profile frame time, memory, texture uploads, particle counts and long-run stability.
- Reuse particle objects and avoid per-frame allocations in hot render/update loops.
- Acceptance: no recurring frame spikes, leaks, crashes or GL errors during an extended run.

## 8. Release verification
- Run unit tests and static gameplay checks.
- Build the signed release APK, verify its signature and versioned filename, upload the artifact and publish the GitHub Release.
- Acceptance: CI is green and the release asset is downloadable. Follow with a physical-device playtest before calling the game fully device-verified.

## Current work
- Trail surface attachment, movement drift, contact glow and biome-coloured trail accents are being implemented first.
- Shop transaction tests exist. Run progression settlement is now isolated and covered for lifetime records, per-level records, multi-level unlocks, and replaying earlier stages. Cold-restart verification still requires an Android device/emulator.
- A successful CI build is not a substitute for a physical-device playtest.
