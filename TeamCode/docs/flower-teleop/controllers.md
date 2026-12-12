# Flower Teleop controllers

Gamepad 1 is the driver. The driver also runs the intake and fires the pollen shooter. Gamepad 2 runs the flower basket, the sorter, and the flower extractor. Saved speeds, travel counts, and servo positions are changed in [trim](trim.md). Device ports and configuration names are in [wiring](wiring.md). The Driver Hub lines are in [telemetry](telemetry.md).

## Gamepad 1: driver, intake, and shooter

The driver controls a mecanum drive. The left stick moves the robot, and the right stick turns it. Forward, strafe, and turn can be used together. If a combined command would ask the wheels for more than full power, every wheel is scaled down by the same amount so the direction stays the same. A saved max-speed percentage is then applied to all four wheels. It starts at 100%.

Holding L1 replaces the max-speed percentage with the saved slow-speed percentage. Slow speed starts at 30%. Releasing L1 returns to the max-speed percentage.

The intake keeps running after its button is released. D-pad up runs it forward at its saved speed. D-pad down runs it in reverse at half of that speed. D-pad left stops it. Left wins if it is held with up or down. Holding up and down together does nothing. Changing between forward and reverse stops the motor briefly before the new direction starts.

Hold R2 at least halfway to shoot. `pollen_flywheel` spins toward its saved RPM, which starts at 3000. `pollen_gate` is the positional servo that blocks or opens the path into the wheel. It starts closed at 0.20 and open at 0.80. The gate moves to its open position only while R2 stays held and the measured flywheel speed is within 100 RPM of the target. Releasing R2 closes the gate immediately and commands the flywheel to stop. A saved target of 0 never opens the gate. The operator's R2 does not fire the shooter.

Hold Cross to anchor the robot. Cross is the X button. On the press, Flower Teleop remembers the heading from the Control Hub IMU. While Cross stays held, the sticks and L1 are ignored. The wheels get no forward or strafe power, so brake mode only resists a shove passively. Yaw power twists the robot back toward the remembered heading. Releasing Cross returns the sticks and L1 to normal on the next loop. If the IMU is not in the configuration, Cross leaves the drive alone and the anchor line says not configured.

Hold R1, the right bumper, to sweep. On the press, Flower Teleop remembers the heading. The first move turns clockwise by the saved sweep angle, which starts at 15 degrees. The turn holds a steady rate until the heading reaches that side, then the robot swings to the same angle on the other side of the remembered heading. It does not slow to a stop between sides. It keeps swinging from side to side until R1 is released. Each swing after the first one covers twice the saved angle. The left stick still drives, and L1 still selects slow speed for that driving. The right stick is ignored while R1 is held. Changing sweep yaw while R1 is held moves the two sides immediately. The remembered heading stays the one from the press. R1 wins if it is held together with Cross. Releasing R1 returns the right stick on the next loop. A saved angle below 2 degrees does not move. If the IMU is not in the configuration, R1 leaves the drive alone and the sweep line says not configured. Circle, Square, Triangle, and d-pad right are unused.

| Control | What it does |
| --- | --- |
| Left stick | Drive forward, back, and strafe |
| Right stick | Rotate |
| L1 (left bumper) | Drive at the slow-speed percentage while held |
| D-pad up | Run the intake forward |
| D-pad down | Run the intake in reverse |
| D-pad left | Stop the intake |
| R1 (right bumper) | Sweep the heading back and forth while held |
| R2 (right trigger) | Spin the flywheel and open the pollen gate while the wheel is at speed |
| Cross | Hold heading while held |

## Gamepad 2: basket and servos

### Flower basket

`flower_slide` raises and lowers the basket. The program treats the position at startup as zero, so the slide must be down before the OpMode starts. Raise and lower are saved travel counts, not positions. Each starts at 3 turns. Slide speed starts at 60%. `flower_gate` is the servo on the basket.

L1 drives the slide up by the saved raise turns, measured from where it is when L1 is pressed. For the first 60 seconds after Play, L1 does nothing. Items cannot go into the flowers until the last minute of the two-minute teleop, so the slide stays down until that window opens. The basket line on the driver station counts it down, for example `raise in 0:42`. A finger already holding L1 starts the raise on the first loop after 60 seconds. Turning [auto stop](trim.md) off for practice does not remove this lock.

Once a raise is allowed, the gate stays closed while the slide moves. When that travel finishes, the gate opens and the motor keeps holding that position until L2 is pressed. L2 closes the gate, holds the slide while it waits 0.3 seconds, then drives down by the saved lower turns from where the slide is after that wait. Power goes to zero when the lower travel finishes, and the gate closes. A press replaces a move that is still running. Holding L1 and L2 together keeps the raise. Releasing both leaves the basket where that move stopped. Changing the turn counts while a move is running applies to the next press.

Square toggles `flower_gate` open and closed only while the basket is lowered, so nectar collected early can be dumped without raising the slide. Square does nothing while the slide is moving, while it is raised, after a stall, and while trim is on. Starting a raise closes the gate for the lift. The basket line reads `lowered, gate open` while that dump gate is open.

If the slide motor stays at or above 8 amps for 0.15 seconds, power goes to zero. A lower that stalls is treated as down, because the carriage has reached the bottom. A raise that stalls keeps the gate closed and the basket reports stalled. The button that caused the stop has to be released before the next press will move the slide again.

| Control | What it does |
| --- | --- |
| L1 (left bumper) | Raise the slide, then open the gate. Ignored for the first 60 seconds |
| L2 (left trigger) | Close the gate, then lower the slide |
| Square | Toggle the gate while the basket is lowered |

### Sorter and extractor

`pollen_sorter` chooses where intake pollen goes. A match starts with it at the magazine position, which feeds the shooter. The other position sends pollen to the apparatus at the top of the viper slide. Click the right stick to toggle. The click does nothing while trim is on.

`flower_extractor` is the servo that pulls pollen out of the bottom of a flower. A match starts with it off. Click the left stick to toggle it on or off. The click does nothing while trim is on.

| Control | What it does |
| --- | --- |
| Right stick click | Toggle the sorter between magazine and basket |
| Left stick click | Toggle the flower extractor on or off |

[Flower Teleop](../flower-teleop.md) · [Telemetry](telemetry.md) · [Trim](trim.md) · [Wiring](wiring.md)
