# How a route is measured

The raw points from the phone are kept as they are. The route is worked out from them, so a better version of this can always start over. The code is in `core/model/.../route` and has no Android in it.

1. **Throw out the impossible.** Points worse than 60 m, faster than the sport allows, or far from where the movement was heading. If six doubted points in a row agree with each other, the old place was wrong, and the route starts again from the new one without counting the jump.
2. **Smooth, forwards and then backwards.** A Kalman filter that expects steady movement. Going back over the result removes its delay, which would otherwise cut every corner. The faster someone moves, the harder they may brake or turn, so a walker who runs for the bus is followed like a runner.
3. **Find stops.** Staying inside a small circle for 15 seconds, while the GPS measures no speed. If the place is sharp (10 m or better) and does not change, that alone is enough: an emulator kept repeating the last speed after a stop, and a phone may too. A turnaround leaves the circle, so it is not a stop.
4. **Measure.** The length of the line. The worse the accuracy, the more the speed measured by the GPS counts instead, because smoothing rounds off corners.
5. **Bridge gaps over 10 seconds.** A straight line, or counted steps times the person's own stride if that is longer. Bridged metres are remembered, and a record may not contain more than 5% of them.

## What is saved while recording

Every GPS point, the step count every 2 seconds and the air pressure every 5 seconds, each written to the database as it arrives. Steps need a permission and pressure needs a sensor. Without them the recording still works: gaps become straight lines and heights come from GPS.

Air pressure gives the shape of a hill and GPS gives its height above the sea: one shift for the whole route, the middle of all differences. If pressure covers less than 80% of the points, it is not used at all, because a mix would climb at every change between the two. Weather can move the pressure by about 1 hPa an hour, which looks like 8 m. That is not corrected yet.

`RouteRepository` works the route out again from these each time it is asked. The live distance does the same from the saved points, so after the app is killed it continues from the same number.

Climbing is counted from each valley to the next top, once the change is larger than the noise: 6 m for GPS, 1.5 m for a barometer.

## Results

The target is under 2% error. These are **simulated** routes with a known length and slowly wandering GPS errors, 20 different ones each. They show that the method works. They do not show how good it is on a real phone outdoors. That is not proven, and the owner does not test by walking (`docs/REVIEW.md`, 24).

| Route | Worst error |
|---|---|
| Winding run, open sky, 30 min | 0.6% |
| Running track, 5 km | 1.0% |
| City blocks with tall buildings and 140 m jumps | 1.5% |
| 90 s tunnel with a corner, bridged by steps | 0.6% |
| Six-hour hike with rests | 1.2% |
| A walk with a run for the bus | 1.9% |

The distance shown **while** recording cannot know what comes next. Measured speed counts for more there. Worst error against the truth: 2.2% on a walk, 1.8% with a run for the bus. Against the final distance: 0.6% open sky, 2.3% city, 0.9% with a stop every two minutes.

Before steps 3 and 4 were improved, the city was 5.8% short and the hike 3% long.

## On the emulator, 1 January 2027

A straight walk fed to the emulator as GPS positions and falling air pressure, with the screen off for a third of it and the app killed in the middle. True length 68.4 m and climb 7.1 m. Shown while recording: 69 m. Final: 69 m and 7 m. The recording carried on by itself after the kill, with one gap of 7 seconds, and the wake lock and sensors were released at the end.

The emulator has no step counter, so bridging with real steps is not tested on any device yet.
