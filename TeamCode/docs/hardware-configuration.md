# Robot hardware configuration

Match Teleop and Experimental Teleop use one robot configuration. Create it on the Driver Hub, save it, and make it the active configuration. Each program looks up a device by the configuration name. Type that name exactly, including the underscores.

The Expansion Hub is a second hub. Connect it to the Control Hub with the RS485 data cable and the power lead. On the Driver Hub, open the menu, choose **Configure Robot**, then **New**. Open **Control Hub Portal**, then **Scan**. The Control Hub and the Expansion Hub should both appear. If the Expansion Hub does not appear, check that cable and the power lead, then scan again.

Basic Auto uses the same motors and servos as Match Teleop.

## Match Teleop

| Hub | Connection | Port | Device to add | Configuration name | Connected device |
| --- | --- | --- | --- | --- | --- |
| Control Hub | Motor | 0 | Motor | `front_left_drive` | Front left mecanum drive motor |
| Control Hub | Motor | 1 | Motor | `back_left_drive` | Back left mecanum drive motor |
| Control Hub | Motor | 2 | Motor | `front_right_drive` | Front right mecanum drive motor |
| Control Hub | Motor | 3 | Motor | `back_right_drive` | Back right mecanum drive motor |
| Expansion Hub | Motor | 0 | Motor | `intake_motor` | Intake motor |
| Expansion Hub | Motor | 1 | Motor | `nectar_shooter` | Nectar shooter wheel motor |
| Expansion Hub | Motor | 2 | Motor | `pollen_shooter` | Pollen shooter wheel motor |
| Expansion Hub | Servo | 0 | Servo | `nectar_gate` | Nectar shooter gate, goBILDA 2000-0025-0002 |
| Expansion Hub | Servo | 1 | Servo | `pollen_gate` | Pollen shooter gate, goBILDA 2000-0025-0002 |

The drive motors run without encoder devices. Add each gate as a Servo in its factory positional mode. A missing motor or servo stops Match Teleop when it starts.

## Experimental Teleop

Experimental Teleop uses every Match Teleop device, plus the sensors below. A motor, servo, or sensor that is missing is ignored, and this OpMode still starts. Match Teleop still stops when a motor or servo is missing.

| Hub | Connection | Port | Device to add | Configuration name | Connected device |
| --- | --- | --- | --- | --- | --- |
| Control Hub | Motor | 0 | Motor | `front_left_drive` | Front left mecanum drive motor |
| Control Hub | Motor | 1 | Motor | `back_left_drive` | Back left mecanum drive motor |
| Control Hub | Motor | 2 | Motor | `front_right_drive` | Front right mecanum drive motor |
| Control Hub | Motor | 3 | Motor | `back_right_drive` | Back right mecanum drive motor |
| Expansion Hub | Motor | 0 | Motor | `intake_motor` | Intake motor |
| Expansion Hub | Motor | 1 | Motor | `nectar_shooter` | Nectar shooter wheel motor |
| Expansion Hub | Motor | 2 | Motor | `pollen_shooter` | Pollen shooter wheel motor |
| Expansion Hub | Servo | 0 | Servo | `nectar_gate` | Nectar shooter gate, goBILDA 2000-0025-0002 |
| Expansion Hub | Servo | 1 | Servo | `pollen_gate` | Pollen shooter gate, goBILDA 2000-0025-0002 |
| Control Hub | I2C | 0 | goBILDA Pinpoint Odometry Computer | `pinpoint` | Pinpoint from the 4-bar odometry pack |
| Control Hub | I2C | 1 | HuskyLens | `huskylens` | HuskyLens camera |
| Control Hub | I2C | 2 | REV Color Sensor V3 | `color_sensor` | REV Color Sensor V3 |
| Control Hub | USB | 3.0 (blue) | Logitech C270 shown after scan | `webcam` | Logitech C270 HD webcam |
| Control Hub | Digital | 1 | REV Touch Sensor | `touch_sensor` | REV Touch Sensor, plugged into the jack labeled 0-1 |
| Control Hub | Digital | 2 | Digital Device | `limit_switch` | REV Magnetic Limit Switch, plugged into the jack labeled 2-3 |
| Control Hub | Analog | 0 | Analog Input | `ranger` | SWYFT Ranger Distance Sensor |

The two 4-bar odometry pods do not get hub ports or configuration names. Plug the forward pod into the Pinpoint X encoder port and the strafe pod into the Pinpoint Y encoder port. The USB-C port is for the computer. Each digital jack is one plug with two channels: the jack labeled 0-1 is configuration ports 0 and 1, 2-3 is ports 2 and 3, and the same pattern continues through 6-7. The touch sensor only uses the odd channel, so it is configured on port 1 and port 0 of that jack stays empty. The magnetic limit switch is added as a Digital Device on port 2, and port 3 of that jack stays empty. A low signal is pressed. Leave both small switches on the Ranger slid toward the ranging window so the inch reading uses the factory 20° conversion.
