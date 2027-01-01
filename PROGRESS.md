# Progress

Updated 1 January 2027.

## Now: Phase 0, foundations and risk tests

- [x] Repo, modules, convention plugins, CI, agent guide
- [x] Backend skeleton: token check, device registration, test push, 23 tests
- [x] Strict lint, static analysis, 24 Android tests
- [x] In-app updater, tested end to end on the emulator (see `docs/SPIKES.md`)
- [x] The experiment screens: glass over a map, steps, recording
- [x] Signing key, GitHub secrets, Firebase project, Worker and database
- [x] v0.0.1 and v0.0.2 published. 0.0.1 updated itself to 0.0.2 from GitHub on the emulator
- [x] Sign-in, phone registration and account deletion, tested against the live server on the emulator
- [ ] **Owner:** back up the signing key, register the app with Google (`docs/SETUP.md`, steps 1 and 2)
- [ ] **Owner:** on the S23+ with 0.0.5, a 30-minute walk recording and one more steps result
- [x] Google sign-in on the S23+, and real pushes on the emulator
- [x] A push received on the S23+
- [x] Real blur over the map at 120 Hz on the S23+: passed
- [ ] Adjust the architecture to the phone results, then close Phase 0

## Next: Phase 1, design system and motion lab

Do not start before Phase 0 is closed and the owner says so.

## Known issues

- Firebase still allows sign-in without a name, which the emulator test needs. Turn it off before Phase 4.
- At 1.5x text, MapLibre's own attribution line is cut short. Phase 3 brings our own map style and control.
- The logo, colours and components are working versions. Phase 1 replaces them.
- Hilt 2.61 cannot read Kotlin 2.5 metadata by itself. `fit.hilt` pins a newer reader. Remove the pin when Hilt catches up.
- Coil, Ktor in a shared `core:network` and H3 are not added until something uses them.
- Baseline and Startup Profiles come with the first real screens. The start-up benchmark is ready.
