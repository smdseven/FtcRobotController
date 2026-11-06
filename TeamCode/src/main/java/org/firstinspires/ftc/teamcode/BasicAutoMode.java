package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.util.ElapsedTime;

import java.util.Locale;

/*
 * Basic Auto asks the driver to choose an alliance during init, then waits for Play.
 * Both alliances run the same route: drive forward, strafe right, pause, shoot pollen,
 * drive forward, and strafe left. Alliance is not saved and does not change the route.
 *
 * Gamepad 1 selects a setting with the D-pad. The right stick raises or lowers it.
 * Stick up chooses Blue and stick down chooses Red. The four drive times start from
 * the last saved values. Hold Triangle for 3 seconds to edit them. Hold Cross for
 * 3 seconds, after an alliance is chosen, to leave init. Then press Play on the
 * Driver Hub.
 *
 * Drive times are stored in the Control Hub app's shared preferences and committed
 * as they change. The wheels are commanded at a fixed power with no teleop speed
 * scale, so a max-speed trim does not change how far a timed segment travels.
 * Motors and both shooters are stopped when the route ends or the opmode is stopped.
 * Selecting this OpMode also preselects Match Teleop for the driver-controlled period.
 */
@Autonomous(name = "Basic Auto", group = "Auto", preselectTeleOp = "Match Teleop")
public class BasicAutoMode extends LinearOpMode {

    private static final String PREFS_NAME = "basic_auto";
    private static final String KEY_FORWARD = "forward_seconds";
    private static final String KEY_STRAFE_RIGHT = "strafe_right_seconds";
    private static final String KEY_FORWARD_AGAIN = "forward_again_seconds";
    private static final String KEY_STRAFE_LEFT = "strafe_left_seconds";

    private static final double INITIAL_SECONDS = 3.0;
    private static final double MIN_SECONDS = 0.0;
    private static final double MAX_SECONDS = 10.0;
    private static final double TIME_CHANGE_PER_SECOND = 0.1;
    private static final double DRIVE_POWER = 0.6;
    private static final double PAUSE_SECONDS = 0.5;
    private static final float STICK_DEADZONE = 0.05f;
    private static final double HOLD_SECONDS = 3.0;
    private static final long LOOP_SLEEP_MS = 20;

    @Override
    public void runOpMode() {
        MecanumDrive drive = new MecanumDrive(hardwareMap);
        Shooters shooters = new Shooters(hardwareMap);
        drive.init();
        shooters.init();

        SharedPreferences preferences =
                hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        try {
            Route route = configure(preferences);
            if (route == null) {
                return;
            }

            telemetry.clear();
            telemetry.addData("Status", "Press Play");
            addRouteTelemetry(route, null);
            telemetry.update();

            waitForStart();

            if (opModeIsActive()) {
                driveFor(drive, route, DRIVE_POWER, 0, route.forwardSeconds, "Forward");
                driveFor(drive, route, 0, DRIVE_POWER, route.strafeRightSeconds, "Strafe right");
                pause(drive, route);
                shootPollen(drive, shooters, route);
                driveFor(drive, route, DRIVE_POWER, 0, route.forwardAgainSeconds, "Forward again");
                driveFor(drive, route, 0, -DRIVE_POWER, route.strafeLeftSeconds, "Strafe left");
            }

            if (opModeIsActive()) {
                telemetry.clear();
                telemetry.addData("Status", "Complete");
                telemetry.addData("Alliance", route.alliance.label());
                telemetry.update();
            }
        } finally {
            drive.stop();
            shooters.stop();
        }
    }

    /**
     * Runs until Cross has been held for 3 seconds with an alliance chosen, or until stop.
     * Returns null when stop ends init before the driver confirms.
     */
    private Route configure(SharedPreferences preferences) {
        Route route = Route.load(preferences);
        Setting selected = Setting.ALLIANCE;
        boolean timesUnlocked = false;
        boolean ignoreCrossUntilRelease = false;
        double triangleHoldSeconds = 0;
        double crossHoldSeconds = 0;
        ElapsedTime loopTimer = new ElapsedTime();

        while (!isStopRequested()) {
            double loopSeconds = loopTimer.seconds();
            loopTimer.reset();

            if (!timesUnlocked) {
                if (gamepad1.triangle) {
                    triangleHoldSeconds += loopSeconds;
                    if (triangleHoldSeconds >= HOLD_SECONDS) {
                        timesUnlocked = true;
                        triangleHoldSeconds = 0;
                        // The press that started this hold stays stored until read.
                        // Clear it so it cannot be mistaken for a later command.
                        gamepad1.triangleWasPressed();
                        // A D-pad press from before editing must not change the setting on entry.
                        gamepad1.dpadUpWasPressed();
                        gamepad1.dpadDownWasPressed();
                    }
                } else {
                    triangleHoldSeconds = 0;
                }
            }

            if (gamepad1.dpadUpWasPressed()) {
                selected = adjacent(selected, -1);
            } else if (gamepad1.dpadDownWasPressed()) {
                selected = adjacent(selected, 1);
            }

            if (selected == Setting.ALLIANCE) {
                if (gamepad1.right_stick_y < -STICK_DEADZONE) {
                    route.alliance = Alliance.BLUE;
                } else if (gamepad1.right_stick_y > STICK_DEADZONE) {
                    route.alliance = Alliance.RED;
                }
            } else if (timesUnlocked) {
                route.adjust(preferences, selected, stickDelta(gamepad1.right_stick_y, loopSeconds));
            }

            boolean crossConfirmed = false;
            if (ignoreCrossUntilRelease) {
                if (!gamepad1.cross) {
                    ignoreCrossUntilRelease = false;
                    crossHoldSeconds = 0;
                }
            } else if (gamepad1.cross) {
                crossHoldSeconds += loopSeconds;
                if (crossHoldSeconds >= HOLD_SECONDS) {
                    if (route.alliance != null) {
                        crossConfirmed = true;
                    } else {
                        // A color chosen while Cross is still down must not finish init.
                        ignoreCrossUntilRelease = true;
                    }
                }
            } else {
                crossHoldSeconds = 0;
            }

            String status;
            if (ignoreCrossUntilRelease) {
                status = "Release Cross, then hold it again";
            } else if (route.alliance == null) {
                status = "Select an alliance";
            } else {
                status = "Hold Cross 3s to finish";
            }
            telemetry.clear();
            telemetry.addData("Status", status);
            addRouteTelemetry(route, selected);
            telemetry.addData("Times", timesUnlocked ? "unlocked" : "hold Triangle 3s");
            if (!timesUnlocked && triangleHoldSeconds > 0) {
                telemetry.addData("Triangle hold", "%.1f s", triangleHoldSeconds);
            }
            if (!ignoreCrossUntilRelease && crossHoldSeconds > 0) {
                telemetry.addData("Cross hold", "%.1f s", crossHoldSeconds);
            }
            telemetry.update();

            if (crossConfirmed) {
                return route;
            }

            try {
                Thread.sleep(LOOP_SLEEP_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    private void addRouteTelemetry(Route route, Setting selected) {
        String alliance = route.alliance == null ? "not selected" : route.alliance.label();
        telemetry.addData("Alliance", marked(Setting.ALLIANCE, selected, alliance));
        telemetry.addData("Forward", marked(Setting.FORWARD, selected, formatSeconds(route.forwardSeconds)));
        telemetry.addData("Strafe right",
                marked(Setting.STRAFE_RIGHT, selected, formatSeconds(route.strafeRightSeconds)));
        telemetry.addData("Forward again",
                marked(Setting.FORWARD_AGAIN, selected, formatSeconds(route.forwardAgainSeconds)));
        telemetry.addData("Strafe left",
                marked(Setting.STRAFE_LEFT, selected, formatSeconds(route.strafeLeftSeconds)));
    }

    private void driveFor(
            MecanumDrive drive, Route route, double axial, double lateral, double seconds, String label) {
        if (seconds <= 0 || !opModeIsActive()) {
            return;
        }
        ElapsedTime timer = new ElapsedTime();
        drive.driveUnscaled(axial, lateral, 0);
        while (opModeIsActive() && timer.seconds() < seconds) {
            telemetry.clear();
            telemetry.addData("Status", label);
            telemetry.addData("Alliance", route.alliance.label());
            telemetry.addData("Path", "%4.1f / %.2f s", timer.seconds(), seconds);
            telemetry.update();
        }
        drive.stop();
    }

    private void pause(MecanumDrive drive, Route route) {
        if (!opModeIsActive()) {
            return;
        }
        drive.stop();
        ElapsedTime timer = new ElapsedTime();
        while (opModeIsActive() && timer.seconds() < PAUSE_SECONDS) {
            telemetry.clear();
            telemetry.addData("Status", "Pause");
            telemetry.addData("Alliance", route.alliance.label());
            telemetry.addData("Path", "%4.1f / %.2f s", timer.seconds(), PAUSE_SECONDS);
            telemetry.update();
        }
    }

    private void shootPollen(MecanumDrive drive, Shooters shooters, Route route) {
        if (!opModeIsActive()) {
            return;
        }
        drive.stop();
        shooters.startPollen();
        ElapsedTime loopTimer = new ElapsedTime();
        while (opModeIsActive() && shooters.isPollenBusy()) {
            double loopSeconds = loopTimer.seconds();
            loopTimer.reset();
            shooters.update(loopSeconds);
            telemetry.clear();
            telemetry.addData("Status", "Pollen");
            telemetry.addData("Alliance", route.alliance.label());
            telemetry.addData("Path", shooters.pollenStatus());
            telemetry.update();
        }
    }

    private static Setting adjacent(Setting selected, int direction) {
        Setting[] settings = Setting.values();
        int index = selected.ordinal() + direction;
        if (index < 0) {
            index = settings.length - 1;
        } else if (index >= settings.length) {
            index = 0;
        }
        return settings[index];
    }

    private static String marked(Setting setting, Setting selected, String value) {
        if (setting == selected) {
            return "> " + value;
        }
        return value;
    }

    private static String formatSeconds(double seconds) {
        return String.format(Locale.US, "%.2f s", seconds);
    }

    private static double stickDelta(float stickY, double loopSeconds) {
        if (Math.abs(stickY) < STICK_DEADZONE) {
            return 0;
        }
        // Stick up is negative. Negating it makes up increase the time and down decrease it.
        return -stickY * TIME_CHANGE_PER_SECOND * loopSeconds;
    }

    private static double readSeconds(SharedPreferences preferences, String key) {
        return clampTime(preferences.getFloat(key, (float) INITIAL_SECONDS));
    }

    private static double clampTime(double seconds) {
        return Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
    }

    private enum Alliance {
        BLUE("Blue"),
        RED("Red");

        private final String label;

        Alliance(String label) {
            this.label = label;
        }

        private String label() {
            return label;
        }
    }

    private enum Setting {
        ALLIANCE,
        FORWARD,
        STRAFE_RIGHT,
        FORWARD_AGAIN,
        STRAFE_LEFT
    }

    private static final class Route {
        private double forwardSeconds;
        private double strafeRightSeconds;
        private double forwardAgainSeconds;
        private double strafeLeftSeconds;
        private Alliance alliance;

        private static Route load(SharedPreferences preferences) {
            Route route = new Route();
            route.forwardSeconds = readSeconds(preferences, KEY_FORWARD);
            route.strafeRightSeconds = readSeconds(preferences, KEY_STRAFE_RIGHT);
            route.forwardAgainSeconds = readSeconds(preferences, KEY_FORWARD_AGAIN);
            route.strafeLeftSeconds = readSeconds(preferences, KEY_STRAFE_LEFT);
            return route;
        }

        private void adjust(SharedPreferences preferences, Setting selected, double delta) {
            if (delta == 0) {
                return;
            }
            if (selected == Setting.FORWARD) {
                forwardSeconds = writeTime(preferences, KEY_FORWARD, forwardSeconds, delta);
            } else if (selected == Setting.STRAFE_RIGHT) {
                strafeRightSeconds = writeTime(preferences, KEY_STRAFE_RIGHT, strafeRightSeconds, delta);
            } else if (selected == Setting.FORWARD_AGAIN) {
                forwardAgainSeconds = writeTime(preferences, KEY_FORWARD_AGAIN, forwardAgainSeconds, delta);
            } else if (selected == Setting.STRAFE_LEFT) {
                strafeLeftSeconds = writeTime(preferences, KEY_STRAFE_LEFT, strafeLeftSeconds, delta);
            }
        }

        private static double writeTime(
                SharedPreferences preferences, String key, double current, double delta) {
            double updated = clampTime(current + delta);
            if (updated == current) {
                return current;
            }
            preferences.edit().putFloat(key, (float) updated).commit();
            return updated;
        }
    }
}
