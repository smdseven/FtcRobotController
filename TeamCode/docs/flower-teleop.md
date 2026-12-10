# Flower Teleop controllers

Flower Teleop uses two controllers. Gamepad 1 is the driver. The driver also runs the intake and fires the pollen shooter. Gamepad 2 runs the flower basket, the sorter, and the flower extractor.

Select **Flower Teleop** on the Driver Station. The button names below follow the labels in the robot code: Cross, Circle, Square, Triangle, L1, L2, R1, and R2. On an Xbox-style pad those are A, B, X, Y, LB, LT, RB, and RT.

Match Teleop is a separate program and still uses the nectar shooter and the servo-gated pollen shooter.

## Gamepad 1: driver, intake, and shooter

The driver controls a mecanum drive. The left stick moves the robot, and the right stick turns it. Forward, strafe, and turn can be used together. If a combined command would ask the wheels for more than full power, every wheel is scaled down by the same amount so the direction stays the same. A saved max-speed percentage is then applied to all four wheels. It starts at 100%.

Holding L1 replaces the max-speed percentage with the saved slow-speed percentage. Slow speed starts at 30%. Releasing L1 returns to the max-speed percentage.

The intake keeps running after its button is released. D-pad up runs it forward at its saved speed. D-pad down runs it in reverse at half of that speed. D-pad left stops it. Left wins if it is held with up or down. Holding up and down together does nothing. Changing between forward and reverse stops the motor briefly before the new direction starts.

Hold R2 at least halfway to shoot. `pollen_flywheel` is the goBILDA 6000 RPM motor. Plug its encoder into the encoder port beside that motor. `pollen_gate` is the positional servo that blocks or opens the path into the wheel. It starts closed at 0.20 and open at 0.80. The flywheel spins toward its saved RPM, which starts at 3000 and can be trimmed up to 6000. The gate moves to its open position only while R2 stays held and the measured flywheel speed is within 100 RPM of the target. Releasing R2 closes the gate immediately and commands the flywheel to stop. A saved target of 0 never opens the gate. The operator's R2 does not fire the shooter.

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

`flower_slide` is the goBILDA 312 RPM viper-slide motor. Plug its encoder into the encoder port beside that motor. One rotation is 537.7 encoder ticks. The program treats the position at startup as zero, so the slide must be down before the OpMode starts. Raise and lower are saved travel counts, not positions. Each starts at 3 turns. Slide speed starts at 60%. `flower_gate` is the servo on top of the slide.

L1 drives the slide up by the saved raise turns, measured from where it is when L1 is pressed. For the first 60 seconds after Play, L1 does nothing. Items cannot go into the flowers until the last minute of the two-minute teleop, so the slide stays down until that window opens. The basket line on the driver station counts it down, for example `raise in 0:42`. A finger already holding L1 starts the raise on the first loop after 60 seconds. Turning auto stop off for practice does not remove this lock.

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

## Trim

Hold Triangle for 3 seconds. Trim turns on. Releasing Triangle after that hold does not turn trim off. D-pad up and down choose the value, and the list wraps. The right stick raises or lowers the selected value. Only the vertical axis matters, and a stick barely off center is ignored. Press Triangle once to leave trim. The values are stored on the Control Hub as they change.

In order, the choices are flywheel RPM, shooter closed, shooter open, intake speed, drive max, drive slow, sweep yaw, slide raise, slide lower, slide speed, gate closed, gate open, sorter magazine, sorter basket, extractor off, extractor on, hub logo, hub usb, auto stop, and stop time.

At full deflection, flywheel RPM changes by 300 RPM per second and stays from 0 to 6000. Sweep yaw changes by 20 degrees per second and stays from 0 to 45. Stop time changes by 30 seconds per second and stays from 0:30 to 3:00. Slide raise and slide lower change by one turn per second and stay from 0 to 30. Drive speeds, intake speed, slide speed, and every servo position change by 20 percentage points per second and stay from 0 to 1.

Auto stop starts on. Stop time starts at 2:00. Elapsed time starts when Play is pressed. When auto stop is on and that time is reached, the drive, intake, flywheel, and slide motors are commanded to stop, and the controls no longer move the motors or servos. The auto stop line says stopped. Stick up on the auto stop choice turns it on, and stick down turns it off. The stick must return to center before the next step. Turn auto stop off for practice.

Hub logo is the direction the REV logo faces. Hub usb is the direction the USB ports face. Each facing is up, down, forward, backward, left, or right. The default is logo up and USB forward. The right stick steps one facing at a time, and it must return to center before the next step. Stick up selects the next facing in that order. Stick down selects the previous one. A facing that would put the logo and the USB ports on the same axis is skipped. Changing either facing applies it to the hub IMU immediately and drops the anchor's remembered heading.

While shooter open or shooter closed is selected, the pollen gate moves to that position. Leaving that choice returns the gate to closed, unless the driver is holding R2 and the flywheel is at speed, in which case it returns to open. While gate open or gate closed is selected, the flower gate moves to that position. While sorter magazine or sorter basket is selected, the sorter servo moves to that position. While extractor off or extractor on is selected, the extractor servo moves there. Leaving a flower-gate choice returns the flower gate to closed while the basket is down, and to open while the basket is raised. Leaving trim returns the sorter and extractor to the side or state last chosen by its stick click.

## Battery

The Driver Station telemetry shows the robot battery voltage. The charge percentage is estimated from that voltage, from 10 V empty to 14.5 V full. The Control Hub reports 0% through Android's battery level, so that reading is not used.

## Motor current

The Driver Station shows the current draw of the four drive motors and of the intake, flywheel, and slide. A motor marked OVER, and named on the Overload line, is drawing at least 8 amps. The mark does not stop the drive, intake, or flywheel. The slide motor stops if it stays at that current for 0.15 seconds.

## Driver Hub configuration

Create one configuration on the Driver Hub, save it, and make it the active configuration. Flower Teleop looks up each device by the configuration name. Type that name exactly, including the underscores.

The Expansion Hub is a second hub. Connect it to the Control Hub with the RS485 data cable and the power lead. On the Driver Hub, open the menu, choose **Configure Robot**, then **New**. Open **Control Hub Portal**, then **Scan**. The Control Hub and the Expansion Hub should both appear. If the Expansion Hub does not appear, check that cable and the power lead, then scan again.

Open the Control Hub for the four drive motors. Open the Expansion Hub for the intake, the flywheel, the slide, and the four servos. On a motor row, choose **Motor** and type the name. On a servo row, choose **Servo**.

| Hub | Connection | Port | Device to add | Configuration name | Connected device |
| --- | --- | --- | --- | --- | --- |
| Control Hub | Motor | 0 | Motor | `front_left_drive` | Front left mecanum drive motor |
| Control Hub | Motor | 1 | Motor | `back_left_drive` | Back left mecanum drive motor |
| Control Hub | Motor | 2 | Motor | `front_right_drive` | Front right mecanum drive motor |
| Control Hub | Motor | 3 | Motor | `back_right_drive` | Back right mecanum drive motor |
| Control Hub | I2C | 0 | REV internal IMU (BHI260AP) | `imu` | Control Hub inertial sensor |
| Expansion Hub | Motor | 0 | Motor | `intake_motor` | Intake motor |
| Expansion Hub | Motor | 1 | Motor | `pollen_flywheel` | goBILDA 6000 RPM flywheel |
| Expansion Hub | Motor | 3 | Motor | `flower_slide` | goBILDA 312 RPM viper-slide motor |
| Expansion Hub | Servo | 0 | Servo | `flower_gate` | Gate at the top of the viper slide |
| Expansion Hub | Servo | 1 | Servo | `pollen_sorter` | Servo that selects magazine or basket |
| Expansion Hub | Servo | 2 | Servo | `flower_extractor` | Servo that extracts pollen from a flower |
| Expansion Hub | Servo | 3 | Servo | `pollen_gate` | Gate that opens the path into the flywheel |

The flywheel encoder plugs into Expansion Hub encoder port 1, the jack beside motor 1. The slide encoder plugs into Expansion Hub encoder port 3, the jack beside motor 3. An encoder does not get its own row in the configuration. The drive motors do not use an encoder. Expansion Hub motor port 2 is unused.

Scan does not add the Control Hub IMU. Open the Control Hub, open **I2C Bus 0**, and add **REV internal IMU (BHI260AP)**. On an older Control Hub the menu name is **REV internal IMU (BNO055)**. Name that device `imu`. A missing motor or servo stops Flower Teleop when it starts. A missing IMU does not. Cross keeps driving normally until the IMU is in the active configuration.
