package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.ElapsedTime;

/*
 * Flower Teleop uses the same mecanum drive as Match Teleop. The driver also runs
 * the intake. The operator runs the pollen flywheel, the flower basket, the pollen
 * sorter, and the flower extractor. Match Teleop is unchanged.
 *
 * Gamepad 1: left stick drives, right stick turns, R2 holds slow speed, Circle runs
 * the intake forward, Square runs it in reverse, and Cross stops it.
 * Gamepad 2: L1 raises the basket and opens its gate, L2 closes the gate and lowers
 * the basket, R2 spins the flywheel and feeds pollen once the wheel is at speed.
 * A right-stick click toggles the sorter. A left-stick click toggles the extractor.
 * Hold Triangle for 3 seconds to enter trim. A later press leaves trim.
 */
@TeleOp(name = "Flower Teleop", group = "Drive")
public class FlowerTeleOp extends LinearOpMode {

    private static final float STICK_DEADZONE = 0.05f;
    private static final double TRIM_ENTER_HOLD_SECONDS = 3.0;

    private final ElapsedTime runtime = new ElapsedTime();
    private final ElapsedTime loopTimer = new ElapsedTime();
    private boolean speedTrimEnabled = false;
    private double triangleHoldSeconds = 0;
    private boolean ignoreTriangleUntilRelease = false;
    private TrimTarget trimTarget = TrimTarget.FLYWHEEL_RPM;

    @Override
    public void runOpMode() {
        MecanumDrive drive = new MecanumDrive(hardwareMap);
        Intake intake = new Intake(hardwareMap);
        PollenShooter pollen = new PollenShooter(hardwareMap);
        FlowerBasket basket = new FlowerBasket(hardwareMap);
        PollenSorter sorter = new PollenSorter(hardwareMap);
        FlowerExtractor extractor = new FlowerExtractor(hardwareMap);
        drive.init();
        intake.init();
        pollen.init();
        basket.init();
        sorter.init();
        extractor.init();

        telemetry.addData("Status", "Initialized");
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
            boolean slowDrive = gamepad1.right_trigger_pressed;
            drive.drive(axial, lateral, yaw, slowDrive);
            readIntakeControls(intake);
            readOperatorControls(drive, intake, pollen, basket, sorter, extractor, loopSeconds);

            telemetry.addData("Status", "Run Time: " + runtime.toString());
            telemetry.addData("Forward / Strafe / Turn", "%4.2f, %4.2f, %4.2f", axial, lateral, yaw);
            telemetry.addData("Drive", slowDrive ? "slow %d%%" : "max %d%%",
                    Math.round((slowDrive ? drive.getSlowScale() : drive.getMaxScale()) * 100));
            telemetry.addData("Intake", intake.status());
            telemetry.addData("Flywheel", "%.0f / %.0f rpm", pollen.getMeasuredRpm(), pollen.getTargetRpm());
            telemetry.addData("Feed", pollen.feedStatus());
            telemetry.addData("Basket", basket.status());
            telemetry.addData("Sorter", sorter.getSide() == PollenSorter.Side.MAGAZINE ? "magazine" : "basket");
            telemetry.addData("Extractor", extractor.getState() == FlowerExtractor.State.ON ? "on" : "off");
            if (speedTrimEnabled) {
                telemetry.addData("Trim", trimTarget.label());
                telemetry.addData("Value", formatTrim(trimTarget, drive, intake, pollen, basket, sorter, extractor));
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
    }

    private void readIntakeControls(Intake intake) {
        if (gamepad1.cross) {
            intake.request(Intake.Direction.STOPPED);
        } else if (gamepad1.circle && !gamepad1.square) {
            intake.request(Intake.Direction.FORWARD);
        } else if (gamepad1.square && !gamepad1.circle) {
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
            double loopSeconds) {
        updateSpeedTrim(drive, intake, pollen, basket, sorter, extractor, loopSeconds);

        if (speedTrimEnabled) {
            if (gamepad2.dpadUpWasPressed()) {
                trimTarget = adjacentTarget(-1);
            } else if (gamepad2.dpadDownWasPressed()) {
                trimTarget = adjacentTarget(1);
            }
            adjustTrim(
                    trimTarget,
                    stickDelta(gamepad2.right_stick_y, loopSeconds, trimTarget.changePerSecond()),
                    drive,
                    intake,
                    pollen,
                    basket,
                    sorter,
                    extractor);
            gamepad2.leftStickButtonWasPressed();
            gamepad2.rightStickButtonWasPressed();
            sorter.setPreview(sorterPreview());
            extractor.setPreview(extractorPreview());
            basket.setGatePreview(trimTarget == TrimTarget.GATE_OPEN, trimTarget == TrimTarget.GATE_CLOSED);
        } else {
            sorter.setPreview(null);
            extractor.setPreview(null);
            basket.setGatePreview(false, false);
            if (gamepad2.rightStickButtonWasPressed()) {
                sorter.toggle();
            }
            if (gamepad2.leftStickButtonWasPressed()) {
                extractor.toggle();
            }
        }

        if (gamepad2.left_bumper) {
            basket.requestRaised(true);
        } else if (gamepad2.left_trigger_pressed) {
            basket.requestRaised(false);
        }

        pollen.setFeeding(gamepad2.right_trigger_pressed);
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
            FlowerExtractor extractor) {
        switch (target) {
            case FLYWHEEL_RPM:
                pollen.adjustRpm(delta);
                break;
            case FEED_POWER:
                pollen.adjustFeedPower(delta);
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
            case SLIDE_ROTATIONS:
                basket.adjustRotations(delta);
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
            FlowerExtractor extractor) {
        switch (target) {
            case FLYWHEEL_RPM:
                return pollen.formatRpm();
            case FEED_POWER:
                return pollen.formatFeedPower();
            case INTAKE_SPEED:
                return percent(intake.getSpeed());
            case DRIVE_MAX:
                return percent(drive.getMaxScale());
            case DRIVE_SLOW:
                return percent(drive.getSlowScale());
            case SLIDE_ROTATIONS:
                return basket.formatRotations();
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
            default:
                return "";
        }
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
        FEED_POWER("feed power"),
        INTAKE_SPEED("intake speed"),
        DRIVE_MAX("drive max"),
        DRIVE_SLOW("drive slow"),
        SLIDE_ROTATIONS("slide rotations"),
        GATE_CLOSED("gate closed"),
        GATE_OPEN("gate open"),
        SORTER_MAGAZINE("sorter magazine"),
        SORTER_BASKET("sorter basket"),
        EXTRACTOR_OFF("extractor off"),
        EXTRACTOR_ON("extractor on");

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
                case SLIDE_ROTATIONS:
                    return FlowerBasket.ROTATION_CHANGE_PER_SECOND;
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
