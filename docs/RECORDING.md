# How a route is measured

The raw points from the phone are kept as they are. The route is worked out from them, so a better version of this can always start over. The code is in `core/model/.../route` and has no Android in it.

1. **Throw out the impossible.** Points worse than 60 m, faster than the sport allows, or far from where the movement was heading. If six doubted points in a row agree with each other, the old place was wrong, and the route starts again from the new one without counting the jump.
2. **Smooth, forwards and then backwards.** A Kalman filter that expects steady movement. Going back over the result removes its delay, which would otherwise cut every corner.
3. **Find stops.** Staying inside a small circle for 15 seconds, while the GPS measures no speed. A turnaround leaves the circle, so it is not a stop.
4. **Measure.** The length of the line. The worse the accuracy, the more the speed measured by the GPS counts instead, because smoothing rounds off corners.
5. **Bridge gaps over 10 seconds.** A straight line, or counted steps times the person's own stride if that is longer. Bridged metres are remembered, and a record may not contain more than 5% of them.

Climbing is counted from each valley to the next top, once the change is larger than the noise: 6 m for GPS, 1.5 m for a barometer.

## Results

The target is under 2% error. These are **simulated** routes with a known length and slowly wandering GPS errors, 20 different ones each. They show that the method works. They do not show how good it is on a real phone: that needs real recordings on routes of known length, which is part of Phase 3.

| Route | Worst error |
|---|---|
| Winding run, open sky, 30 min | 0.6% |
| Running track, 5 km | 0.9% |
| City blocks with tall buildings and 140 m jumps | 1.5% |
| 90 s tunnel with a corner, bridged by steps | 0.6% |
| Six-hour hike with rests | 1.1% |

Before steps 3 and 4 were improved, the city was 5.8% short and the hike 3% long.
