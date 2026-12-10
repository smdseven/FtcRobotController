package org.firstinspires.ftc.teamcode;

import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.ElapsedTime;

import java.util.Locale;

/*
 * Flower Teleop uses the same mecanum drive as Match Teleop. The driver also runs
 * the intake and fires the pollen shooter. The operator runs the flower basket,
 * the pollen sorter, and the flower extractor. Match Teleop is unchanged.
 *
 * Gamepad 1: left stick drives, right stick turns, and L1 holds slow speed.
 * D-pad up runs the intake forward, d-pad down runs it in reverse, and d-pad left
 * stops it. R2 spins the flywheel and opens the pollen gate once the wheel is at speed.
 * Cross holds the robot's heading. R1 sweeps the heading back and forth. Circle, Square,
 * and Triangle are unused.
 * Gamepad 2: L1 raises the basket and opens its gate, and L2 closes the gate and
 * lowers the basket. L1 does nothing for the first 60 seconds after Play.
 * Square toggles the basket gate while the slide is down. A right-stick click
 * toggles the sorter. A left-stick click toggles the extractor. Hold Triangle
 * for 3 seconds to enter trim. A later press leaves trim. Auto stop shuts the
 * motors and servos down at the saved match time. It starts on, at 2:00. Turn
 * it off in trim for practice. The 60 second raise lock stays on either way.
 */
@TeleOp(name = "Flower Teleop", group = "Drive")
public class FlowerTeleOp extends LinearOpMode {

    private static final float STICK_DEADZONE = 0.05f;
    private static final double TRIM_ENTER_HOLD_SECONDS = 3.0;
    private static final double FULL_BATTERY_VOLTAGE = 14.5;
    private static final double EMPTY_BATTERY_VOLTAGE = 10.0;
    private static final double BASKET_RAISE_LOCK_SECONDS = 60.0;

    private final ElapsedTime runtime = new ElapsedTime();
    private final ElapsedTime loopTimer = new ElapsedTime();
    private boolean speedTrimEnabled = false;
    private double triangleHoldSeconds = 0;
    private boolean ignoreTriangleUntilRelease = false;
    private boolean hubStickCentered = false;
    private TrimTarget trimTarget = TrimTarget.FLYWHEEL_RPM;

    @Override
    public void runOpMode() {
        for (LynxModule module : hardwareMap.getAll(LynxModule.class)) {
            module.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }

        MotorCurrents currents = new MotorCurrents();
        MecanumDrive drive = new MecanumDrive(hardwareMap);
        Intake intake = new Intake(hardwareMap);
        PollenShooter pollen = new PollenShooter(hardwareMap);
        FlowerBasket basket = new FlowerBasket(hardwareMap);
        PollenSorter sorter = new PollenSorter(hardwareMap);
        FlowerExtractor extractor = new FlowerExtractor(hardwareMap);
        HeadingAnchor anchor = new HeadingAnchor(hardwareMap);
        YawSweep sweep = new YawSweep(hardwareMap, anchor);
        MatchLimit matchLimit = new MatchLimit(hardwareMap);
        drive.init(currents);
        intake.init(currents);
        pollen.init(currents);
        basket.init(currents);
        sorter.init();
        extractor.init();
        anchor.init();
        sweep.init();
        matchLimit.init();

        telemetry.addData("Status", "Initialized");
        telemetry.addData("Battery", batteryStatus());
        telemetry.addData("Auto stop", matchLimit.formatEnabled() + " " + matchLimit.formatSeconds());
        telemetry.addData("Anchor", anchor.status());
        telemetry.addData("Sweep", sweep.status());
        telemetry.update();

        waitForStart();
        runtime.reset();
        loopTimer.reset();

        while (opModeIsActive()) {
            double loopSeconds = loopTimer.seconds();
            loopTimer.reset();

            double axial = -gamepad1.left_stick_y;
            double lateral = gamepad1.left_stick_x;
            double yaw = gamepad1.right_stick_x;
            boolean slowDrive = gamepad1.left_bumper;
            boolean stopped = matchLimit.expired(runtime.seconds());
            boolean sweeping = false;
            boolean anchored = false;
            if (stopped) {
                sweep.release();
                anchor.release();
                drive.stop();
                intake.request(Intake.Direction.STOPPED);
                pollen.stop();
                basket.stop();
            } else {
                sweeping = gamepad1.right_bumper && anchor.available();
                anchored = !sweeping && gamepad1.cross && anchor.available();
                if (sweeping) {
                    anchor.release();
                    double scale = slowDrive ? drive.getSlowScale() : drive.getMaxScale();
                    drive.driveUnscaled(axial * scale, lateral * scale, sweep.yawPower());
                } else if (anchored) {
                    sweep.release();
                    anchor.hold(drive);
                } else {
                    sweep.release();
                    anchor.release();
                    drive.drive(axial, lateral, yaw, slowDrive);
                }
                readIntakeControls(intake);
                pollen.setFeeding(gamepad1.right_trigger_pressed);
                readOperatorControls(
                        drive, intake, pollen, basket, sorter, extractor, anchor, sweep, matchLimit,
                        loopSeconds, runtime.seconds());
            }
            currents.update();

            telemetry.addData("Status", "Run Time: " + runtime.toString());
            telemetry.addData("Battery", batteryStatus());
            telemetry.addData("Auto stop", matchLimit.status(runtime.seconds()));
            telemetry.addData("Forward / Strafe / Turn", "%4.2f, %4.2f, %4.2f", axial, lateral, yaw);
            if (stopped) {
                telemetry.addData("Drive", "stopped");
            } else if (sweeping && slowDrive) {
                telemetry.addData("Drive", "sweep slow %d%%", Math.round(drive.getSlowScale() * 100));
            } else if (sweeping) {
                telemetry.addData("Drive", "sweep");
            } else if (anchored) {
                telemetry.addData("Drive", "anchor");
            } else {
                telemetry.addData("Drive", slowDrive ? "slow %d%%" : "max %d%%",
                        Math.round((slowDrive ? drive.getSlowScale() : drive.getMaxScale()) * 100));
            }
            telemetry.addData("Anchor", anchor.status());
            telemetry.addData("Sweep", sweep.status());
            telemetry.addData("Intake", intake.status());
            telemetry.addData("Flywheel", "%.0f / %.0f rpm", pollen.getMeasuredRpm(), pollen.getTargetRpm());
            telemetry.addData("Pollen gate", pollen.gateStatus());
            telemetry.addData("Basket", basketStatus(basket));
            telemetry.addData("Sorter", sorter.getSide() == PollenSorter.Side.MAGAZINE ? "magazine" : "basket");
            telemetry.addData("Extractor", extractor.getState() == FlowerExtractor.State.ON ? "on" : "off");
            telemetry.addData("Drive current", currents.driveStatus());
            telemetry.addData("Motor current", currents.mechanismStatus());
            String overload = currents.overloadStatus();
            if (!overload.isEmpty()) {
                telemetry.addData("Overload", overload);
            }
            if (speedTrimEnabled) {
                telemetry.addData("Trim", trimTarget.label());
                telemetry.addData("Value", formatTrim(
                        trimTarget, drive, intake, pollen, basket, sorter, extractor, anchor, sweep, matchLimit));
            } else {
                telemetry.addData("Trim", "off");
            }
            telemetry.update();
        }

        pollen.stop();
        basket.stop();
        pollen.save();
        basket.save();
        sorter.save();
        extractor.save();
        intake.save();
        drive.save();
        anchor.save();
        sweep.save();
        matchLimit.save();
    }

    /**
     * Hub voltage is the 12 V battery reading. The Control Hub's Android
     * battery capacity stays at 0, so the percentage is estimated from that
     * voltage: 14.5 V is full and 10 V is empty.
     */
    private String batteryStatus() {
        double voltage = Double.POSITIVE_INFINITY;
        for (VoltageSensor sensor : hardwareMap.voltageSensor) {
            double reading = sensor.getVoltage();
            if (reading > 0) {
                voltage = Math.min(voltage, reading);
            }
        }
        boolean haveVoltage = voltage != Double.POSITIVE_INFINITY;
        int percent = haveVoltage ? batteryPercent(voltage) : reportedBatteryPercent();
        if (!haveVoltage && percent < 0) {
            return "unavailable";
        }
        if (!haveVoltage) {
            return percent + "%";
        }
        return String.format(Locale.US, "%.1f V, %d%%", voltage, percent);
    }

    private int batteryPercent(double voltage) {
        int reported = reportedBatteryPercent();
        if (reported > 0) {
            return reported;
        }
        double fraction = (voltage - EMPTY_BATTERY_VOLTAGE) / (FULL_BATTERY_VOLTAGE - EMPTY_BATTERY_VOLTAGE);
        return (int) Math.round(Math.max(0, Math.min(1, fraction)) * 100);
    }

    private int reportedBatteryPercent() {
        Intent battery = hardwareMap.appContext.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) {
            return -1;
        }
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level < 0 || scale <= 0) {
            return -1;
        }
        return (level * 100) / scale;
    }

    private void readIntakeControls(Intake intake) {
        if (gamepad1.dpad_left) {
            intake.request(Intake.Direction.STOPPED);
        } else if (gamepad1.dpad_up && !gamepad1.dpad_down) {
            intake.request(Intake.Direction.FORWARD);
        } else if (gamepad1.dpad_down && !gamepad1.dpad_up) {
            intake.request(Intake.Direction.REVERSE);
        }
        intake.update();
    }

    private void readOperatorControls(
            MecanumDrive drive,
            Intake intake,
            PollenShooter pollen,
            FlowerBasket basket,
            PollenSorter sorter,
            FlowerExtractor extractor,
            HeadingAnchor anchor,
            YawSweep sweep,
            MatchLimit matchLimit,
            double loopSeconds,
            double elapsedSeconds) {
        updateSpeedTrim(drive, intake, pollen, basket, sorter, extractor, anchor, sweep, matchLimit, loopSeconds);

        if (speedTrimEnabled) {
            if (gamepad2.dpadUpWasPressed()) {
                trimTarget = adjacentTarget(-1);
                hubStickCentered = false;
            } else if (gamepad2.dpadDownWasPressed()) {
                trimTarget = adjacentTarget(1);
                hubStickCentered = false;
            }
            if (trimTarget == TrimTarget.HUB_LOGO || trimTarget == TrimTarget.HUB_USB) {
                adjustHubFacing(gamepad2.right_stick_y, anchor);
            } else if (trimTarget == TrimTarget.AUTO_STOP) {
                adjustAutoStop(gamepad2.right_stick_y, matchLimit);
            } else {
                adjustTrim(
                        trimTarget,
                        stickDelta(gamepad2.right_stick_y, loopSeconds, trimTarget.changePerSecond()),
                        drive,
                        intake,
                        pollen,
                        basket,
                        sorter,
                        extractor,
                        sweep,
                        matchLimit);
            }
            gamepad2.leftStickButtonWasPressed();
            gamepad2.rightStickButtonWasPressed();
            gamepad2.squareWasPressed();
            sorter.setPreview(sorterPreview());
            extractor.setPreview(extractorPreview());
            basket.setGatePreview(trimTarget == TrimTarget.GATE_OPEN, trimTarget == TrimTarget.GATE_CLOSED);
            pollen.setGatePreview(trimTarget == TrimTarget.SHOOTER_OPEN, trimTarget == TrimTarget.SHOOTER_CLOSED);
        } else {
            sorter.setPreview(null);
            extractor.setPreview(null);
            basket.setGatePreview(false, false);
            pollen.setGatePreview(false, false);
            if (gamepad2.rightStickButtonWasPressed()) {
                sorter.toggle();
            }
            if (gamepad2.leftStickButtonWasPressed()) {
                extractor.toggle();
            }
            if (gamepad2.squareWasPressed()) {
                basket.toggleGate();
            }
        }

        boolean raiseLocked = elapsedSeconds < BASKET_RAISE_LOCK_SECONDS;
        if (gamepad2.left_bumper && !raiseLocked) {
            basket.requestRaised(true);
        } else if (gamepad2.left_trigger_pressed) {
            basket.requestRaised(false);
        } else {
            basket.releaseControls();
        }

        pollen.update();
        basket.update();
    }

    private PollenSorter.Side sorterPreview() {
        if (trimTarget == TrimTarget.SORTER_MAGAZINE) {
            return PollenSorter.Side.MAGAZINE;
        }
        if (trimTarget == TrimTarget.SORTER_BASKET) {
            return PollenSorter.Side.BASKET;
        }
        return null;
    }

    private FlowerExtractor.State extractorPreview() {
        if (trimTarget == TrimTarget.EXTRACTOR_OFF) {
            return FlowerExtractor.State.OFF;
        }
        if (trimTarget == TrimTarget.EXTRACTOR_ON) {
            return FlowerExtractor.State.ON;
        }
        return null;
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
            PollenShooter pollen,
            FlowerBasket basket,
            PollenSorter sorter,
            FlowerExtractor extractor,
            YawSweep sweep,
            MatchLimit matchLimit) {
        switch (target) {
            case FLYWHEEL_RPM:
                pollen.adjustRpm(delta);
                break;
            case SHOOTER_CLOSED:
                pollen.adjustClosed(delta);
                break;
            case SHOOTER_OPEN:
                pollen.adjustOpen(delta);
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
            case SWEEP_YAW:
                sweep.adjustDegrees(delta);
                break;
            case SLIDE_RAISE:
                basket.adjustRaise(delta);
                break;
            case SLIDE_LOWER:
                basket.adjustLower(delta);
                break;
            case SLIDE_SPEED:
                basket.adjustSpeed(delta);
                break;
            case GATE_CLOSED:
                basket.adjustClosed(delta);
                break;
            case GATE_OPEN:
                basket.adjustOpen(delta);
                break;
            case SORTER_MAGAZINE:
                sorter.adjustMagazine(delta);
                break;
            case SORTER_BASKET:
                sorter.adjustBasket(delta);
                break;
            case EXTRACTOR_OFF:
                extractor.adjustOff(delta);
                break;
            case EXTRACTOR_ON:
                extractor.adjustOn(delta);
                break;
            case AUTO_STOP:
                break;
            case STOP_TIME:
                matchLimit.adjustSeconds(delta);
                break;
            case HUB_LOGO:
            case HUB_USB:
                break;
            default:
                break;
        }
    }

    private String formatTrim(
            TrimTarget target,
            MecanumDrive drive,
            Intake intake,
            PollenShooter pollen,
            FlowerBasket basket,
            PollenSorter sorter,
            FlowerExtractor extractor,
            HeadingAnchor anchor,
            YawSweep sweep,
            MatchLimit matchLimit) {
        switch (target) {
            case FLYWHEEL_RPM:
                return pollen.formatRpm();
            case SHOOTER_CLOSED:
                return pollen.formatClosed();
            case SHOOTER_OPEN:
                return pollen.formatOpen();
            case INTAKE_SPEED:
                return percent(intake.getSpeed());
            case DRIVE_MAX:
                return percent(drive.getMaxScale());
            case DRIVE_SLOW:
                return percent(drive.getSlowScale());
            case SWEEP_YAW:
                return sweep.formatDegrees();
            case SLIDE_RAISE:
                return basket.formatRaise();
            case SLIDE_LOWER:
                return basket.formatLower();
            case SLIDE_SPEED:
                return basket.formatSpeed();
            case GATE_CLOSED:
                return basket.formatClosed();
            case GATE_OPEN:
                return basket.formatOpen();
            case SORTER_MAGAZINE:
                return sorter.formatMagazine();
            case SORTER_BASKET:
                return sorter.formatBasket();
            case EXTRACTOR_OFF:
                return extractor.formatOff();
            case EXTRACTOR_ON:
                return extractor.formatOn();
            case AUTO_STOP:
                return matchLimit.formatEnabled();
            case STOP_TIME:
                return matchLimit.formatSeconds();
            case HUB_LOGO:
                return anchor.formatLogo();
            case HUB_USB:
                return anchor.formatUsb();
            default:
                return "";
        }
    }

    private String basketStatus(FlowerBasket basket) {
        String status = basket.status();
        double remaining = BASKET_RAISE_LOCK_SECONDS - runtime.seconds();
        if (remaining <= 0) {
            return status;
        }
        int seconds = (int) Math.ceil(remaining);
        return status + String.format(Locale.US, ", raise in %d:%02d", seconds / 60, seconds % 60);
    }

    private static String percent(double fraction) {
        return Math.round(fraction * 100) + "%";
    }

    private void updateSpeedTrim(
            MecanumDrive drive,
            Intake intake,
            PollenShooter pollen,
            FlowerBasket basket,
            PollenSorter sorter,
            FlowerExtractor extractor,
            HeadingAnchor anchor,
            YawSweep sweep,
            MatchLimit matchLimit,
            double loopSeconds) {
        if (!speedTrimEnabled) {
            if (gamepad2.triangle) {
                triangleHoldSeconds += loopSeconds;
                if (triangleHoldSeconds >= TRIM_ENTER_HOLD_SECONDS) {
                    speedTrimEnabled = true;
                    ignoreTriangleUntilRelease = true;
                    triangleHoldSeconds = 0;
                    gamepad2.triangleWasPressed();
                    gamepad2.dpadUpWasPressed();
                    gamepad2.dpadDownWasPressed();
                    gamepad2.leftStickButtonWasPressed();
                    gamepad2.rightStickButtonWasPressed();
                    hubStickCentered = false;
                }
            } else {
                triangleHoldSeconds = 0;
            }
            return;
        }

        if (ignoreTriangleUntilRelease) {
            if (!gamepad2.triangle) {
                ignoreTriangleUntilRelease = false;
            }
            return;
        }

        if (gamepad2.triangleWasPressed()) {
            speedTrimEnabled = false;
            pollen.save();
            basket.save();
            sorter.save();
            extractor.save();
            intake.save();
            drive.save();
            anchor.save();
            sweep.save();
            matchLimit.save();
        }
    }

    /**
     * Auto stop is on or off, not a rate. One deflection steps once, and the
     * stick has to come back to center before the next step. Stick up turns it
     * on. Stick down turns it off.
     */
    private void adjustAutoStop(float stickY, MatchLimit matchLimit) {
        if (Math.abs(stickY) < STICK_DEADZONE) {
            hubStickCentered = true;
            return;
        }
        if (!hubStickCentered) {
            return;
        }
        hubStickCentered = false;
        matchLimit.setEnabled(stickY < 0);
    }

    /**
     * Hub facings are a list, not a rate. One deflection steps once, and the
     * stick has to come back to center before the next step. Stick up steps
     * forward through the facing list.
     */
    private void adjustHubFacing(float stickY, HeadingAnchor anchor) {
        if (Math.abs(stickY) < STICK_DEADZONE) {
            hubStickCentered = true;
            return;
        }
        if (!hubStickCentered) {
            return;
        }
        hubStickCentered = false;
        int direction = stickY < 0 ? 1 : -1;
        if (trimTarget == TrimTarget.HUB_LOGO) {
            anchor.stepLogo(direction);
        } else {
            anchor.stepUsb(direction);
        }
    }

    private double stickDelta(float stickY, double loopSeconds, double changePerSecond) {
        if (Math.abs(stickY) < STICK_DEADZONE) {
            return 0;
        }
        return -stickY * changePerSecond * loopSeconds;
    }

    private enum TrimTarget {
        FLYWHEEL_RPM("flywheel rpm"),
        SHOOTER_CLOSED("shooter closed"),
        SHOOTER_OPEN("shooter open"),
        INTAKE_SPEED("intake speed"),
        DRIVE_MAX("drive max"),
        DRIVE_SLOW("drive slow"),
        SWEEP_YAW("sweep yaw"),
        SLIDE_RAISE("slide raise"),
        SLIDE_LOWER("slide lower"),
        SLIDE_SPEED("slide speed"),
        GATE_CLOSED("gate closed"),
        GATE_OPEN("gate open"),
        SORTER_MAGAZINE("sorter magazine"),
        SORTER_BASKET("sorter basket"),
        EXTRACTOR_OFF("extractor off"),
        EXTRACTOR_ON("extractor on"),
        HUB_LOGO("hub logo"),
        HUB_USB("hub usb"),
        AUTO_STOP("auto stop"),
        STOP_TIME("stop time");

        private final String label;

        TrimTarget(String label) {
            this.label = label;
        }

        private String label() {
            return label;
        }

        private double changePerSecond() {
            switch (this) {
                case FLYWHEEL_RPM:
                    return PollenShooter.RPM_CHANGE_PER_SECOND;
                case SHOOTER_CLOSED:
                case SHOOTER_OPEN:
                    return PollenShooter.POSITION_CHANGE_PER_SECOND;
                case SWEEP_YAW:
                    return YawSweep.DEGREES_CHANGE_PER_SECOND;
                case SLIDE_RAISE:
                case SLIDE_LOWER:
                    return FlowerBasket.ROTATION_CHANGE_PER_SECOND;
                case SLIDE_SPEED:
                    return PollenShooter.POWER_CHANGE_PER_SECOND;
                case HUB_LOGO:
                case HUB_USB:
                case AUTO_STOP:
                    return 0;
                case STOP_TIME:
                    return MatchLimit.SECONDS_CHANGE_PER_SECOND;
                case GATE_CLOSED:
                case GATE_OPEN:
                    return FlowerBasket.POSITION_CHANGE_PER_SECOND;
                case SORTER_MAGAZINE:
                case SORTER_BASKET:
                    return PollenSorter.POSITION_CHANGE_PER_SECOND;
                case EXTRACTOR_OFF:
                case EXTRACTOR_ON:
                    return FlowerExtractor.POSITION_CHANGE_PER_SECOND;
                default:
                    return PollenShooter.POWER_CHANGE_PER_SECOND;
            }
        }
    }
}
