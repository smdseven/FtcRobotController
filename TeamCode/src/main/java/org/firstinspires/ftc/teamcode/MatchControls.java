package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.Telemetry;

/*
 * Drive, intake, shooter, and trim controls shared by Match Teleop and Experimental Teleop.
 * Gamepad 1 drives. Gamepad 2 runs the intake, both shooters, and trim.
 */
class MatchControls {

    private static final float STICK_DEADZONE = 0.05f;
    private static final double TRIM_ENTER_HOLD_SECONDS = 3.0;

    private boolean speedTrimEnabled = false;
    private double triangleHoldSeconds = 0;
    private boolean ignoreTriangleUntilRelease = false;
    private TrimTarget trimTarget = TrimTarget.NECTAR_SPEED;

    static final class DriveCommand {
        final double axial;
        final double lateral;
        final double yaw;
        final boolean slow;

        private DriveCommand(double axial, double lateral, double yaw, boolean slow) {
            this.axial = axial;
            this.lateral = lateral;
            this.yaw = yaw;
            this.slow = slow;
        }
    }

    DriveCommand drive(Gamepad gamepad, MecanumDrive drive) {
        // Left stick forward is negative, so flip it. Positive axial means drive forward.
        double axial = -gamepad.left_stick_y;
        double lateral = gamepad.left_stick_x;
        double yaw = gamepad.right_stick_x;
        boolean slowDrive = gamepad.right_trigger_pressed;
        drive.drive(axial, lateral, yaw, slowDrive);
        return new DriveCommand(axial, lateral, yaw, slowDrive);
    }

    void operate(Gamepad gamepad, MecanumDrive drive, Intake intake, Shooters shooters, double loopSeconds) {
        readIntakeControls(gamepad, intake);
        readOperatorControls(gamepad, drive, intake, shooters, loopSeconds);
    }

    void addMatchTelemetry(
            Telemetry telemetry,
            ElapsedTime runtime,
            DriveCommand command,
            MecanumDrive drive,
            Intake intake,
            Shooters shooters) {
        telemetry.addData("Status", "Run Time: " + runtime.toString());
        telemetry.addData("Forward / Strafe / Turn", "%4.2f, %4.2f, %4.2f",
                command.axial, command.lateral, command.yaw);
        telemetry.addData("Drive", command.slow ? "slow %d%%" : "max %d%%",
                Math.round((command.slow ? drive.getSlowScale() : drive.getMaxScale()) * 100));
        telemetry.addData("Intake", intake.status());
        telemetry.addData("Nectar / Pollen", "%s / %s",
                shooters.nectarStatus(),
                shooters.pollenStatus());
        if (speedTrimEnabled) {
            telemetry.addData("Trim", trimTarget.label());
            telemetry.addData("Value", formatTrim(trimTarget, intake, drive, shooters));
        } else {
            telemetry.addData("Trim", "off");
            telemetry.addData("Nectar / Pollen speed", "%d%% / %d%%",
                    Math.round(shooters.getNectarPower() * 100),
                    Math.round(shooters.getPollenPower() * 100));
        }
    }

    static void stop(MecanumDrive drive, Intake intake, Shooters shooters) {
        shooters.stop();
        shooters.save();
        intake.save();
        drive.save();
    }

    private void readIntakeControls(Gamepad gamepad, Intake intake) {
        // Cross wins over Circle or Square. Circle and Square together are ignored so they cannot fight.
        if (gamepad.cross) {
            intake.request(Intake.Direction.STOPPED);
        } else if (gamepad.circle && !gamepad.square) {
            intake.request(Intake.Direction.FORWARD);
        } else if (gamepad.square && !gamepad.circle) {
            intake.request(Intake.Direction.REVERSE);
        }
        intake.update();
    }

    private void readOperatorControls(
            Gamepad gamepad,
            MecanumDrive drive,
            Intake intake,
            Shooters shooters,
            double loopSeconds) {
        updateSpeedTrim(gamepad, drive, intake, shooters, loopSeconds);

        if (speedTrimEnabled) {
            if (gamepad.dpadUpWasPressed()) {
                trimTarget = adjacentTarget(-1);
            } else if (gamepad.dpadDownWasPressed()) {
                trimTarget = adjacentTarget(1);
            }
            adjustTrim(
                    trimTarget,
                    stickDelta(gamepad.right_stick_y, loopSeconds, trimTarget.changePerSecond()),
                    drive,
                    intake,
                    shooters);
        }

        // An idle gate follows its open position only while that gate's open value is selected.
        shooters.setGatePreview(
                speedTrimEnabled && trimTarget == TrimTarget.NECTAR_OPEN,
                speedTrimEnabled && trimTarget == TrimTarget.POLLEN_OPEN);

        // The bumper wins when it is held with its trigger. Consume the trigger edge
        // so releasing the bumper does not count as a new shot.
        if (gamepad.left_bumper) {
            shooters.cancelNectar();
            gamepad.leftTriggerWasPressed();
        } else if (gamepad.leftTriggerWasPressed()) {
            shooters.startNectar();
        }

        if (gamepad.right_bumper) {
            shooters.cancelPollen();
            gamepad.rightTriggerWasPressed();
        } else if (gamepad.rightTriggerWasPressed()) {
            shooters.startPollen();
        }

        shooters.update(loopSeconds);
    }

    private TrimTarget adjacentTarget(int direction) {
        TrimTarget[] targets = TrimTarget.values();
        int index = trimTarget.ordinal() + direction;
        if (index < 0) {
            index = targets.length - 1;
        } else if (index >= targets.length) {
            index = 0;
        }
        return targets[index];
    }

    private void adjustTrim(
            TrimTarget target,
            double delta,
            MecanumDrive drive,
            Intake intake,
            Shooters shooters) {
        switch (target) {
            case NECTAR_SPEED:
                shooters.adjustNectar(Shooters.Part.SPEED, delta);
                break;
            case POLLEN_SPEED:
                shooters.adjustPollen(Shooters.Part.SPEED, delta);
                break;
            case INTAKE_SPEED:
                intake.adjustSpeed(delta);
                break;
            case DRIVE_MAX:
                drive.adjustMax(delta);
                break;
            case DRIVE_SLOW:
                drive.adjustSlow(delta);
                break;
            case NECTAR_BLOCK:
                shooters.adjustNectar(Shooters.Part.BLOCK, delta);
                break;
            case NECTAR_OPEN:
                shooters.adjustNectar(Shooters.Part.OPEN, delta);
                break;
            case POLLEN_BLOCK:
                shooters.adjustPollen(Shooters.Part.BLOCK, delta);
                break;
            case POLLEN_OPEN:
                shooters.adjustPollen(Shooters.Part.OPEN, delta);
                break;
            case NECTAR_SPIN_UP:
                shooters.adjustNectar(Shooters.Part.SPIN_UP, delta);
                break;
            case NECTAR_RELEASE:
                shooters.adjustNectar(Shooters.Part.RELEASE, delta);
                break;
            case NECTAR_CLOSE:
                shooters.adjustNectar(Shooters.Part.CLOSE, delta);
                break;
            case POLLEN_SPIN_UP:
                shooters.adjustPollen(Shooters.Part.SPIN_UP, delta);
                break;
            case POLLEN_RELEASE:
                shooters.adjustPollen(Shooters.Part.RELEASE, delta);
                break;
            case POLLEN_CLOSE:
                shooters.adjustPollen(Shooters.Part.CLOSE, delta);
                break;
            default:
                break;
        }
    }

    private String formatTrim(TrimTarget target, Intake intake, MecanumDrive drive, Shooters shooters) {
        switch (target) {
            case NECTAR_SPEED:
                return shooters.formatNectar(Shooters.Part.SPEED);
            case POLLEN_SPEED:
                return shooters.formatPollen(Shooters.Part.SPEED);
            case INTAKE_SPEED:
                return percent(intake.getSpeed());
            case DRIVE_MAX:
                return percent(drive.getMaxScale());
            case DRIVE_SLOW:
                return percent(drive.getSlowScale());
            case NECTAR_BLOCK:
                return shooters.formatNectar(Shooters.Part.BLOCK);
            case NECTAR_OPEN:
                return shooters.formatNectar(Shooters.Part.OPEN);
            case POLLEN_BLOCK:
                return shooters.formatPollen(Shooters.Part.BLOCK);
            case POLLEN_OPEN:
                return shooters.formatPollen(Shooters.Part.OPEN);
            case NECTAR_SPIN_UP:
                return shooters.formatNectar(Shooters.Part.SPIN_UP);
            case NECTAR_RELEASE:
                return shooters.formatNectar(Shooters.Part.RELEASE);
            case NECTAR_CLOSE:
                return shooters.formatNectar(Shooters.Part.CLOSE);
            case POLLEN_SPIN_UP:
                return shooters.formatPollen(Shooters.Part.SPIN_UP);
            case POLLEN_RELEASE:
                return shooters.formatPollen(Shooters.Part.RELEASE);
            case POLLEN_CLOSE:
                return shooters.formatPollen(Shooters.Part.CLOSE);
            default:
                return "";
        }
    }

    private static String percent(double fraction) {
        return Math.round(fraction * 100) + "%";
    }

    private void updateSpeedTrim(
            Gamepad gamepad,
            MecanumDrive drive,
            Intake intake,
            Shooters shooters,
            double loopSeconds) {
        if (!speedTrimEnabled) {
            if (gamepad.triangle) {
                triangleHoldSeconds += loopSeconds;
                if (triangleHoldSeconds >= TRIM_ENTER_HOLD_SECONDS) {
                    speedTrimEnabled = true;
                    ignoreTriangleUntilRelease = true;
                    triangleHoldSeconds = 0;
                    // The press that started this hold stays stored until read.
                    // Clear it so releasing Triangle is not treated as the press that leaves trim.
                    gamepad.triangleWasPressed();
                    // A D-pad press from before trim must not change the setting on entry.
                    gamepad.dpadUpWasPressed();
                    gamepad.dpadDownWasPressed();
                }
            } else {
                triangleHoldSeconds = 0;
            }
            return;
        }

        if (ignoreTriangleUntilRelease) {
            if (!gamepad.triangle) {
                ignoreTriangleUntilRelease = false;
            }
            return;
        }

        if (gamepad.triangleWasPressed()) {
            speedTrimEnabled = false;
            shooters.save();
            intake.save();
            drive.save();
        }
    }

    private double stickDelta(float stickY, double loopSeconds, double changePerSecond) {
        if (Math.abs(stickY) < STICK_DEADZONE) {
            return 0;
        }
        // Stick up is negative. Negating it makes up increase the setting and down decrease it.
        return -stickY * changePerSecond * loopSeconds;
    }

    private enum TrimTarget {
        NECTAR_SPEED("nectar speed"),
        POLLEN_SPEED("pollen speed"),
        INTAKE_SPEED("intake speed"),
        DRIVE_MAX("drive max"),
        DRIVE_SLOW("drive slow"),
        NECTAR_BLOCK("nectar block"),
        NECTAR_OPEN("nectar open"),
        POLLEN_BLOCK("pollen block"),
        POLLEN_OPEN("pollen open"),
        NECTAR_SPIN_UP("nectar spin-up"),
        NECTAR_RELEASE("nectar release"),
        NECTAR_CLOSE("nectar close"),
        POLLEN_SPIN_UP("pollen spin-up"),
        POLLEN_RELEASE("pollen release"),
        POLLEN_CLOSE("pollen close");

        private final String label;

        TrimTarget(String label) {
            this.label = label;
        }

        private String label() {
            return label;
        }

        private double changePerSecond() {
            switch (this) {
                case NECTAR_SPIN_UP:
                case NECTAR_RELEASE:
                case NECTAR_CLOSE:
                case POLLEN_SPIN_UP:
                case POLLEN_RELEASE:
                case POLLEN_CLOSE:
                    return Shooters.TIME_CHANGE_PER_SECOND;
                case NECTAR_BLOCK:
                case NECTAR_OPEN:
                case POLLEN_BLOCK:
                case POLLEN_OPEN:
                    return Shooters.POSITION_CHANGE_PER_SECOND;
                default:
                    return Shooters.POWER_CHANGE_PER_SECOND;
            }
        }
    }
}
