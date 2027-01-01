# Progress

Updated 1 January 2027.

## Now: Phase 2, Today

Built and released as 0.1.0. Waiting for the owner to look at it. Phase 3 starts only when the owner says so.

- [x] Welcome in two steps: pick a Ribbon, allow steps
- [x] Today: the track against yesterday, the usual day, the best day and the same weekday, with who is next
- [x] Steps, distance and floors: a page each with day, week, month, year, and a goal
- [x] You: Ribbon, rest days, a day off, units, access, privacy
- [x] Two widgets, race and streak. Read new steps every 30 minutes if allowed
- [x] Baseline and Startup Profiles (`scripts/profile.ps1`)
- [x] Checked on the emulator: dark, light, 1.5x text, Arabic, wide screen, animations off, access refused twice, no data, update from 0.0.7
- [ ] Start-up time on the S23+: target under 1 s, not measured yet
- [ ] TalkBack was checked by its labels only, not by listening to it

The parts below the screens: daily metrics from Health Connect, the race, goals and streaks, choices, and the recording engine for Phase 3 (`docs/RECORDING.md`, simulated only, not proven outdoors).

## Phase 1, design system and motion lab

The owner said to go on, on 1 January 2027. One recording test from Phase 0 is still open. Nobody walks or runs for a test: see `docs/REVIEW.md`, 24.

- [x] Colours in OKLCH, twelve Ribbons tested for colour blindness, type, springs, touch
- [x] Icons, glass, components, three logos
- [x] The gallery app, with moments 2, 3, 4, 11, 12 and 13
- [x] Checked on the emulator: dark, light, 1.5x text, long names, right to left, animations off
- [x] Smoothness on the S23+: the race track, scrolling and folding up pass. Start had 2.06% late, over the 1% limit
- [ ] Start: 3.19% late on the S23+ with look-2, still over 1%. Look-3 says at which moment each late frame comes. Needs one more smoothness check on the S23+
- [x] Logo chosen: Fold. Launcher, themed icon and animated opening are in the app
- [x] The owner approved the look on 1 January 2027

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

## Known issues

- Firebase still allows sign-in without a name, which the emulator test needs. Turn it off before Phase 4.
- At 1.5x text, MapLibre's own attribution line is cut short. Phase 3 brings our own map style and control.
- Hilt 2.61 cannot read Kotlin 2.5 metadata by itself. `fit.hilt` pins a newer reader. Remove the pin when Hilt catches up.
- Coil, Ktor in a shared `core:network` and H3 are not added until something uses them.
