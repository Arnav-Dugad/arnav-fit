# Progress

Updated 1 January 2027.

## Now: Phase 1, design system and motion lab

The owner said to go on, on 1 January 2027. One recording test from Phase 0 is still open. Nobody walks or runs for a test: see `docs/REVIEW.md`, 24.

- [x] Colours in OKLCH, twelve Ribbons tested for colour blindness, type, springs, touch
- [x] Icons, glass, components, three logos
- [x] The gallery app, with moments 2, 3, 4, 11, 12 and 13
- [x] Checked on the emulator: dark, light, 1.5x text, long names, right to left, animations off
- [x] Smoothness on the S23+: the race track, scrolling and folding up pass. Start had 2.06% late, over the 1% limit
- [ ] Start: the cause is fixed (making the map held up the tap). Measure again on the S23+ with look-2
- [x] Logo chosen: Fold. Launcher, themed icon and animated opening are in the app
- [ ] **Owner:** approve the look. No feature screens before that

## Phase 0, foundations and risk tests

- [x] Repo, modules, convention plugins, CI, agent guide
- [x] Backend skeleton: token check, device registration, test push, 23 tests
- [x] Strict lint, static analysis, 24 Android tests
- [x] In-app updater, tested end to end on the emulator (see `docs/SPIKES.md`)
- [x] The experiment screens: glass over a map, steps, recording
- [x] Signing key, GitHub secrets, Firebase project, Worker and database
- [x] v0.0.1 and v0.0.2 published. 0.0.1 updated itself to 0.0.2 from GitHub on the emulator
- [x] Sign-in, phone registration and account deletion, tested against the live server on the emulator
- [ ] **Owner:** back up the signing key, register the app with Google (`docs/SETUP.md`, steps 1 and 2)
- [ ] The 30-minute recording with the screen off. The owner does not test by walking, so the phone can lie by a window
- [x] Google sign-in on the S23+, and real pushes on the emulator
- [x] A push received on the S23+
- [x] Real blur over the map at 120 Hz on the S23+: passed
- [x] Steps: the daily total is right, hours come from the phone's own counter
- [ ] Close Phase 0 when the recording test passes

## Next: Phase 2, Today

No screens before the owner approves the look. The owner asked for work to go on meanwhile, so the parts below them are being built:

- [x] Daily metrics: read from Health Connect, stored on the phone, 29 days of history
- [x] The race against your past self, goal, streak and trend, and one Today state that joins them (`TodayRepository`)
- [x] Choices: goals, rest days, Ribbon, units
- [x] The recording engine for Phase 3: raw points to a trusted route, splits, climb, privacy zones, GPX (`docs/RECORDING.md`). Simulated only, not proven outdoors
- [x] Recordings also save steps and air pressure, and are measured by the engine, live and afterwards (`RouteRepository`). Checked on the emulator, killed halfway
- [x] The numbers behind the detail charts: day, week, month and year
- [ ] Onboarding, Today, metric detail and widgets

## Known issues

- Firebase still allows sign-in without a name, which the emulator test needs. Turn it off before Phase 4.
- At 1.5x text, MapLibre's own attribution line is cut short. Phase 3 brings our own map style and control.
- Hilt 2.61 cannot read Kotlin 2.5 metadata by itself. `fit.hilt` pins a newer reader. Remove the pin when Hilt catches up.
- Coil, Ktor in a shared `core:network` and H3 are not added until something uses them.
- Baseline and Startup Profiles come with the first real screens. The start-up benchmark is ready.
