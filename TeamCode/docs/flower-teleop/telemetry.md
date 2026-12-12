# Flower Teleop telemetry

The Driver Hub lists these lines while Flower Teleop is running. They refresh every loop, in this order. Before Play, the hub shows that the program initialized, the battery, whether auto stop is on and the saved stop time, and whether the anchor and sweep can see the IMU. Button behavior is in [controllers](controllers.md).

| Line | What you see | Why it matters |
| --- | --- | --- |
| Status | `Run Time:` and the elapsed time since Play. | Confirms the match clock that the raise lock and auto stop both use. |
| Battery | Hub voltage and a charge estimate, for example `12.4 V, 53%`. `unavailable` if the hub has no voltage reading. | The percentage is estimated from 10 V empty to 14.5 V full. Android's battery level stays at 0% on the Control Hub, so that reading is ignored. Under load a healthy pack sags into the low 12 V range, so trust the voltage when the percentage looks low while driving. A resting pack near 10 V is nearly empty. |
| Auto stop | Time remaining until the saved stop, `off` when auto stop is disabled, or `stopped` after the time is reached. | `stopped` means the drive, intake, flywheel, and slide have been commanded to stop and the controls no longer move motors or servos. |
| Forward / Strafe / Turn | The stick command as three numbers from -1 to 1, two decimal places. Forward is positive. | This is the request from the sticks, before max speed or slow speed is applied. |
| Drive | `max` or `slow` with the active percentage, `anchor` while Cross is held, `sweep` or `sweep slow` with the slow percentage while R1 is held, or `stopped` after auto stop. | Shows which drive mode is actually in command when more than one button is held. |
| Anchor | `off`, `not configured` when the IMU is missing, or `holding` with the heading error in degrees. | A heading that will not settle, or `not configured`, means Cross is not holding the robot. |
| Sweep | `off`, `not configured` when the IMU is missing, or `clockwise` or `counterclockwise` for the side it is turning toward. | Confirms the sweep is rocking rather than stuck on one side. An angle below 2 degrees stays `off`. |
| Intake | `off`, `forward`, `reverse`, or `switching` during the brief pause between directions. | `switching` is the pause before a direction change. The intake keeps the last direction after the d-pad is released. |
| Flywheel | Measured RPM, then the saved target, for example `2450 / 3000 rpm`. | The pollen gate opens only when the measured speed is within 100 rpm of a target above 0. A target of 0 never opens the gate. |
| Pollen gate | `closed`, `waiting` while R2 is held and the wheel is still coming up to speed, or `open`. | `waiting` means the shot has been requested and the wheel is not at speed yet. Releasing R2 returns the line to `closed`. |
| Basket | `lowered`, `raising`, `raised`, `closing`, `lowering`, or `stalled`. A dump gate that is open while lowered adds `, gate open`. During the first 60 seconds the line also ends with the lock countdown, for example `, raise in 0:42`. | The countdown is the time until L1 can raise the slide. `stalled` means a raise was stopped for overcurrent and the gate stayed closed. `lowered, gate open` means Square has the gate open for a nectar dump. |
| Sorter | `magazine` or `basket`. | `magazine` feeds the shooter. `basket` sends pollen to the top of the slide. |
| Extractor | `on` or `off`. | Shows the last left-stick click. The click does nothing while trim is on, so this line does not change then. |
| Drive current | `FL`, `FR`, `BL`, and `BR`, each with amps to one decimal. A motor at 8 A or more is marked `OVER`. | A sustained high reading on one wheel points at a bound wheel or a stall. The mark does not cut drive power. One motor's amps are read per loop, so the four numbers update in rotation. The `OVER` mark itself is checked every loop. |
| Motor current | `intake`, `flywheel`, and `slide`, in the same amp format, including `OVER`. | Same 8 A mark. Intake and flywheel power stay on. The slide motor is the exception: if it stays at 8 A for 0.15 seconds, its power goes to zero. That stop is described with the basket in [controllers](controllers.md). |
| Overload | The names of every motor currently marked `OVER`, separated by commas. The line is hidden when none are over. | One place to see a stall without reading both current lines. |
| Trim | `off`, or the name of the setting being edited. | `off` means Triangle is not in trim and the match buttons work. |
| Value | The saved number for the setting on the Trim line. Shown only while trim is on. | Confirms the stick is changing the setting you selected. The choices, defaults, and ranges are in [trim](trim.md). |

[Flower Teleop](../flower-teleop.md) · [Controllers](controllers.md) · [Trim](trim.md) · [Wiring](wiring.md)
