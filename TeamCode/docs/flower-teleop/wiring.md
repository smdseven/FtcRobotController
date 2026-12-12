# Flower Teleop wiring

Create one configuration on the Driver Hub, save it, and make it the active configuration. Flower Teleop looks up each device by the configuration name. Type that name exactly, including the underscores. What the controls do with those devices is in [controllers](controllers.md).

The Expansion Hub is a second hub. Connect it to the Control Hub with the RS485 data cable and the power lead. On the Driver Hub, open the menu, choose **Configure Robot**, then **New**. Open **Control Hub Portal**, then **Scan**. The Control Hub and the Expansion Hub should both appear. If the Expansion Hub does not appear, check that cable and the power lead, then scan again.

Open the Control Hub for the four drive motors. Open the Expansion Hub for the intake, the flywheel, the slide, and the four servos. On a motor row, choose **Motor** and type the name. On a servo row, choose **Servo**.

The Control Hub and the Expansion Hub are joined by the RS485 data cable and the power lead. Encoder port N is the jack beside motor port N. The Control Hub IMU is inside the hub. It is configured on I2C Bus 0, and it does not use an external cable.

```mermaid
flowchart TB
  subgraph controlHub [Control Hub]
    direction TB
    chLink["to Expansion Hub"]
    subgraph chMotors [Motor ports]
      direction LR
      chM0["0 front_left_drive"]
      chM1["1 back_left_drive"]
      chM2["2 front_right_drive"]
      chM3["3 back_right_drive"]
    end
    subgraph chEncoders [Encoder ports]
      direction LR
      chE0["0 unused"]
      chE1["1 unused"]
      chE2["2 unused"]
      chE3["3 unused"]
    end
    subgraph chI2c [I2C]
      direction LR
      chI0["Bus 0 internal IMU named imu"]
    end
    subgraph chServos [Servo ports]
      direction LR
      chServo["0-5 unused"]
    end
  end

  subgraph expansionHub [Expansion Hub]
    direction TB
    ehLink["to Control Hub"]
    subgraph ehMotors [Motor ports]
      direction LR
      ehM0["0 intake_motor"]
      ehM1["1 pollen_flywheel"]
      ehM2["2 unused"]
      ehM3["3 flower_slide"]
    end
    subgraph ehEncoders [Encoder ports]
      direction LR
      ehE0["0 unused"]
      ehE1["1 flywheel encoder"]
      ehE2["2 unused"]
      ehE3["3 slide encoder"]
    end
    subgraph ehServos [Servo ports]
      direction LR
      ehS0["0 flower_gate"]
      ehS1["1 pollen_sorter"]
      ehS2["2 flower_extractor"]
      ehS3["3 pollen_gate"]
      ehS4["4 unused"]
      ehS5["5 unused"]
    end
  end
  chLink ---|"RS485 and power"| ehLink
```

Digital and analog ports on both hubs are unused.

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

The flywheel encoder plugs into Expansion Hub encoder port 1, the jack beside motor 1. The slide encoder plugs into Expansion Hub encoder port 3, the jack beside motor 3. One rotation of the slide motor is 537.7 encoder ticks. An encoder does not get its own row in the configuration. The drive motors do not use an encoder. Expansion Hub motor port 2 is unused.

Scan does not add the Control Hub IMU. Open the Control Hub, open **I2C Bus 0**, and add **REV internal IMU (BHI260AP)**. On an older Control Hub the menu name is **REV internal IMU (BNO055)**. Name that device `imu`. A missing motor or servo stops Flower Teleop when it starts. A missing IMU does not. Cross and the heading sweep keep driving normally until the IMU is in the active configuration.

[Flower Teleop](../flower-teleop.md) · [Controllers](controllers.md) · [Telemetry](telemetry.md) · [Trim](trim.md)
