# Flower Teleop trim

Trim changes the saved speeds, servo positions, sweep angle, slide travel, hub facing, and auto stop. What each button does during a match is in [controllers](controllers.md).

Hold Triangle on gamepad 2 for 3 seconds. Trim turns on. Releasing Triangle after that hold does not turn trim off. D-pad up and down choose the value, and the list wraps. The right stick raises or lowers the selected value. Only the vertical axis matters, and a stick barely off center is ignored. Press Triangle once to leave trim. The values are stored on the Control Hub as they change.

The rows below are the order the d-pad walks. A full-stick change is the rate at full deflection. Hub logo, hub usb, and auto stop step once, and the stick has to return to center before the next step.

| Setting | What it does | Default | Range | Full-stick change |
| --- | --- | --- | --- | --- |
| flywheel rpm | Target speed of `pollen_flywheel`. A saved target of 0 never opens the pollen gate. | 3000 rpm | 0 to 6000 rpm | 300 rpm per second |
| shooter closed | `pollen_gate` position that blocks the flywheel. While this choice is selected, the gate moves there. | 0.20 | 0 to 1 | 0.20 per second |
| shooter open | `pollen_gate` position that opens the path into the flywheel. While this choice is selected, the gate moves there. | 0.80 | 0 to 1 | 0.20 per second |
| intake speed | Forward intake power. Reverse runs at half of this speed. | 100% | 0% to 100% | 20 percentage points per second |
| drive max | Power scale for normal driving. | 100% | 0% to 100% | 20 percentage points per second |
| drive slow | Power scale while the driver holds L1. It replaces max speed. | 30% | 0% to 100% | 20 percentage points per second |
| sweep yaw | How far the first sweep turn leaves the remembered heading. Later swings cover twice this angle. An angle below 2 degrees does not move the robot. | 15 degrees | 0 to 45 degrees | 20 degrees per second |
| slide raise | Turns `flower_slide` drives up from where it is when L1 is pressed. | 3 turns | 0 to 30 turns | 1 turn per second |
| slide lower | Turns `flower_slide` drives down after the gate closes. | 3 turns | 0 to 30 turns | 1 turn per second |
| slide speed | Power used while the slide is moving or holding a raise. | 60% | 0% to 100% | 20 percentage points per second |
| gate closed | `flower_gate` position while the basket is down, moving, or closing. While this choice is selected, the gate moves there. | 0.20 | 0 to 1 | 0.20 per second |
| gate open | `flower_gate` position when a raise finishes. While this choice is selected, the gate moves there. | 0.80 | 0 to 1 | 0.20 per second |
| sorter magazine | `pollen_sorter` position that feeds the shooter. While this choice is selected, the sorter moves there. | 0.20 | 0 to 1 | 0.20 per second |
| sorter basket | `pollen_sorter` position that sends pollen to the top of the slide. While this choice is selected, the sorter moves there. | 0.80 | 0 to 1 | 0.20 per second |
| extractor off | `flower_extractor` position when it is off. While this choice is selected, the extractor moves there. | 0.20 | 0 to 1 | 0.20 per second |
| extractor on | `flower_extractor` position when it is on. While this choice is selected, the extractor moves there. | 0.80 | 0 to 1 | 0.20 per second |
| hub logo | Direction the REV logo faces. Stick up selects the next facing and stick down selects the previous one. A facing on the same axis as the USB ports is skipped. Changing it applies to the hub IMU immediately and drops the anchor's remembered heading. | up | up, down, forward, backward, left, or right | one facing |
| hub usb | Direction the USB ports face. Stick up selects the next facing and stick down selects the previous one. A facing on the same axis as the logo is skipped. Changing it applies to the hub IMU immediately and drops the anchor's remembered heading. | forward | up, down, forward, backward, left, or right | one facing |
| auto stop | When on, the drive, intake, flywheel, and slide stop at the stop time, and the controls no longer move the motors or servos. Stick up turns it on and stick down turns it off. Turning it off for practice does not remove the 60 second raise lock. | on | on or off | one step |
| stop time | Elapsed time after Play when auto stop shuts the robot down. The auto stop line says stopped once that time is reached. | 2:00 | 0:30 to 3:00 | 30 seconds per second |

Leaving shooter open or shooter closed returns the pollen gate to closed, unless the driver is holding R2 and the flywheel is at speed, in which case it returns to open. Leaving a flower-gate choice returns `flower_gate` to closed while the basket is down, and to open while the basket is raised. Leaving trim returns the sorter and extractor to the side or state last chosen by its stick click.

[Flower Teleop](../flower-teleop.md) · [Controllers](controllers.md) · [Telemetry](telemetry.md) · [Wiring](wiring.md)
