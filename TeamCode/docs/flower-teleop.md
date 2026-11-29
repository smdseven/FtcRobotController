# Flower Teleop controllers

Flower Teleop uses two controllers. Gamepad 1 is the driver and also runs the intake. Gamepad 2 runs the pollen shooter, the flower basket, the sorter, and the flower extractor.

Select **Flower Teleop** on the Driver Station. The button names below follow the labels in the robot code: Cross, Circle, Square, Triangle, L1, L2, and R2. On an Xbox-style pad those are A, B, X, Y, LB, LT, and RT.

Match Teleop is a separate program and still uses the nectar shooter and the servo-gated pollen shooter.

## Gamepad 1: driver and intake

The driver controls a mecanum drive. The left stick moves the robot, and the right stick turns it. Forward, strafe, and turn can be used together. If a combined command would ask the wheels for more than full power, every wheel is scaled down by the same amount so the direction stays the same. A saved max-speed percentage is then applied to all four wheels. It starts at 100%.

Holding R2 at least halfway replaces the max-speed percentage with the saved slow-speed percentage. Slow speed starts at 30%. Releasing R2 returns to the max-speed percentage.

The intake keeps running after its button is released. Circle runs it forward at its saved speed. Square runs it in reverse at half of that speed. Cross stops it. Cross wins if it is held with Circle or Square. Holding Circle and Square together does nothing. Changing between forward and reverse stops the motor briefly before the new direction starts.

| Control | What it does |
| --- | --- |
| Left stick | Drive forward, back, and strafe |
| Right stick | Rotate |
| R2 (right trigger) | Drive at the slow-speed percentage while held |
| Circle | Run the intake forward |
| Square | Run the intake in reverse |
| Cross | Stop the intake |

## Gamepad 2: shooter, basket, and servos

### Pollen shooter

`pollen_flywheel` is the goBILDA 6000 RPM motor. Plug its encoder into the encoder port beside that motor. `pollen_feed` is the goBILDA 435 RPM motor. It has no encoder in this program.

Hold R2 at least halfway. The flywheel spins toward its saved RPM, which starts at 3000 and can be trimmed up to 6000. The feed motor runs at its saved power, which starts at 50%, only while R2 stays held and the measured flywheel speed is within 100 RPM of the target. Releasing R2 stops the feed immediately and commands the flywheel to stop. A saved target of 0 never runs the feed.

| Control | What it does |
| --- | --- |
| R2 (right trigger) | Spin the flywheel and feed pollen while the wheel is at speed |

### Flower basket

`flower_slide` is the goBILDA 312 RPM viper-slide motor. Plug its encoder into the encoder port beside that motor. One saved rotation is 537.7 encoder ticks. The program treats the position at startup as fully down, so the slide must be down before the OpMode starts. `flower_gate` is the servo on top of the slide.

L1 latches a raise. The slide drives to the saved number of rotations, which starts at 3, and the gate stays closed while it moves. When the slide arrives, the gate opens. L2 latches the reverse. The gate closes, the program waits 0.3 seconds, and then the slide returns to zero. Holding L1 and L2 together keeps the raise. Releasing both leaves the basket where that last command put it.

| Control | What it does |
| --- | --- |
| L1 (left bumper) | Raise the slide, then open the gate |
| L2 (left trigger) | Close the gate, then lower the slide |

### Sorter and extractor

`pollen_sorter` chooses where intake pollen goes. A match starts with it at the magazine position, which feeds the shooter. The other position sends pollen to the apparatus at the top of the viper slide. Click the right stick to toggle. The click does nothing while trim is on.

`flower_extractor` is the servo that pulls pollen out of the bottom of a flower. A match starts with it off. Click the left stick to toggle it on or off. The click does nothing while trim is on.

| Control | What it does |
| --- | --- |
| Right stick click | Toggle the sorter between magazine and basket |
| Left stick click | Toggle the flower extractor on or off |

## Trim

Hold Triangle for 3 seconds. Trim turns on. Releasing Triangle after that hold does not turn trim off. D-pad up and down choose the value, and the list wraps. The right stick raises or lowers the selected value. Only the vertical axis matters, and a stick barely off center is ignored. Press Triangle once to leave trim. The values are stored on the Control Hub as they change.

In order, the choices are flywheel RPM, feed power, intake speed, drive max, drive slow, slide rotations, gate closed, gate open, sorter magazine, sorter basket, extractor off, and extractor on.

At full deflection, flywheel RPM changes by 300 RPM per second and stays from 0 to 6000. Slide rotations change by one turn per second and stay from 0 to 30. Feed power, drive speeds, intake speed, and every servo position change by 20 percentage points per second and stay from 0 to 1.

While gate open or gate closed is selected, the flower gate moves to that position. While sorter magazine or sorter basket is selected, the sorter servo moves to that position. While extractor off or extractor on is selected, the extractor servo moves there. Leaving a gate choice returns the gate to closed while the basket is down, and to open while the basket is raised. Leaving trim returns the sorter and extractor to the side or state last chosen by its stick click.

## Driver Hub configuration

Create one configuration on the Driver Hub, save it, and make it the active configuration. Flower Teleop looks up each device by the configuration name. Type that name exactly, including the underscores.

The Expansion Hub is a second hub. Connect it to the Control Hub with the RS485 data cable and the power lead. On the Driver Hub, open the menu, choose **Configure Robot**, then **New**. Open **Control Hub Portal**, then **Scan**. The Control Hub and the Expansion Hub should both appear. If the Expansion Hub does not appear, check that cable and the power lead, then scan again.

Open the Control Hub for the four drive motors. Open the Expansion Hub for the intake, the pollen motors, the slide, and the three servos. On a motor row, choose **Motor** and type the name. On a servo row, choose **Servo**.

| Hub | Connection | Port | Device to add | Configuration name | Connected device |
| --- | --- | --- | --- | --- | --- |
| Control Hub | Motor | 0 | Motor | `front_left_drive` | Front left mecanum drive motor |
| Control Hub | Motor | 1 | Motor | `back_left_drive` | Back left mecanum drive motor |
| Control Hub | Motor | 2 | Motor | `front_right_drive` | Front right mecanum drive motor |
| Control Hub | Motor | 3 | Motor | `back_right_drive` | Back right mecanum drive motor |
| Expansion Hub | Motor | 0 | Motor | `intake_motor` | Intake motor |
| Expansion Hub | Motor | 1 | Motor | `pollen_flywheel` | goBILDA 6000 RPM flywheel |
| Expansion Hub | Motor | 2 | Motor | `pollen_feed` | goBILDA 435 RPM feed motor |
| Expansion Hub | Motor | 3 | Motor | `flower_slide` | goBILDA 312 RPM viper-slide motor |
| Expansion Hub | Servo | 0 | Servo | `flower_gate` | Gate at the top of the viper slide |
| Expansion Hub | Servo | 1 | Servo | `pollen_sorter` | Servo that selects magazine or basket |
| Expansion Hub | Servo | 2 | Servo | `flower_extractor` | Servo that extracts pollen from a flower |

The flywheel encoder plugs into Expansion Hub encoder port 1, the jack beside motor 1. The slide encoder plugs into Expansion Hub encoder port 3, the jack beside motor 3. An encoder does not get its own row in the configuration. The feed motor and the drive motors do not use an encoder. A missing motor or servo stops Flower Teleop when it starts.
