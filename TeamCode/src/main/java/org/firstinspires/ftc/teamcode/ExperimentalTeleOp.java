package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.Telemetry;

/*
 * Experimental Teleop drives and runs the intake and shooters the same way as Match Teleop,
 * and adds sensor telemetry. Match Teleop is unchanged and remains the match program.
 *
 * Gamepad 1 D-pad up and down change the telemetry page. D-pad left and right change the
 * HuskyLens algorithm. Cross resets the Pinpoint pose and IMU, so the robot must be still.
 * The Driver Hub camera stream shows the Logitech C270.
 *
 * Configure these names: pinpoint, huskylens, webcam, color_sensor, touch_sensor,
 * limit_switch, and ranger. Give each I2C device its own port. A missing motor, servo,
 * or sensor is ignored and does not stop this OpMode. Match Teleop still requires every
 * motor and servo. The Ranger reading assumes the factory 20 degree mode, with both
 * switches toward the sensor.
 */
@TeleOp(name = "Experimental Teleop", group = "Drive")
public class ExperimentalTeleOp extends LinearOpMode {

    private final ElapsedTime runtime = new ElapsedTime();
    private final ElapsedTime loopTimer = new ElapsedTime();

    @Override
    public void runOpMode() {
        MecanumDrive drive = new MecanumDrive(hardwareMap);
        Intake intake = new Intake(hardwareMap);
        Shooters shooters = new Shooters(hardwareMap);
        drive.initAllowingMissing();
        intake.initAllowingMissing();
        shooters.initAllowingMissing();
        MatchControls controls = new MatchControls();
        ExperimentalSensors sensors = new ExperimentalSensors();
        sensors.start(hardwareMap);
        ExperimentalSensors.SensorPage page = ExperimentalSensors.SensorPage.MATCH;

        try {
            telemetry.addData("Status", "Initialized");
            telemetry.addData("Sensors", sensors.foundSummary());
            addIgnored(telemetry, drive, intake, shooters);
            telemetry.update();

            waitForStart();
            runtime.reset();
            loopTimer.reset();

            while (opModeIsActive()) {
                double loopSeconds = loopTimer.seconds();
                loopTimer.reset();

                MatchControls.DriveCommand command = controls.drive(gamepad1, drive);
                controls.operate(gamepad2, drive, intake, shooters, loopSeconds);

                if (gamepad1.dpadUpWasPressed()) {
                    page = ExperimentalSensors.SensorPage.adjacent(page, -1);
                } else if (gamepad1.dpadDownWasPressed()) {
                    page = ExperimentalSensors.SensorPage.adjacent(page, 1);
                }
                if (gamepad1.dpadLeftWasPressed()) {
                    sensors.cycleAlgorithm(-1);
                } else if (gamepad1.dpadRightWasPressed()) {
                    sensors.cycleAlgorithm(1);
                }
                if (gamepad1.crossWasPressed()) {
                    sensors.resetPinpoint();
                }
                sensors.update();

                telemetry.clear();
                telemetry.addData("Page", "%s  (D-pad up/down)", page.label());
                if (page == ExperimentalSensors.SensorPage.MATCH) {
                    controls.addMatchTelemetry(telemetry, runtime, command, drive, intake, shooters);
                } else {
                    sensors.addTelemetry(telemetry, page);
                }
                addIgnored(telemetry, drive, intake, shooters);
                telemetry.update();
            }
        } finally {
            sensors.close();
            MatchControls.stop(drive, intake, shooters);
        }
    }

    private static void addIgnored(
            Telemetry telemetry,
            MecanumDrive drive,
            Intake intake,
            Shooters shooters) {
        String ignored = join(drive.missingDevices(), intake.missingDevices(), shooters.missingDevices());
        if (!ignored.isEmpty()) {
            telemetry.addData("Ignored", ignored);
        }
    }

    private static String join(String... parts) {
        StringBuilder joined = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isEmpty()) {
                continue;
            }
            if (joined.length() > 0) {
                joined.append(", ");
            }
            joined.append(part);
        }
        return joined.toString();
    }
}
