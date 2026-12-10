package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.util.ElapsedTime;

import java.util.Locale;

/*
 * Basic Auto asks the driver to choose an alliance during init, then waits for Play.
 * Both alliances run the same ten saved actions. Alliance is not saved and does not
 * change the route.
 *
 * Gamepad 1 selects Alliance or one action with D-pad up and down. The right stick
 * chooses Blue (up) or Red (down) while Alliance is selected. Hold Triangle for
 * 3 seconds to edit the actions. D-pad left and right then cycle the selected action:
 * Forward, Backward, Left, Right, Pause, or Shoot. Left and Right strafe. The right
 * stick raises or lowers that action's duration. Shoot ignores the stick, because its
 * duration is not used. A duration of 0 skips a drive or a pause. Hold Cross for
 * 3 seconds, after an alliance is chosen, to leave init. Then press Play on the
 * Driver Hub.
 *
 * Each action and its duration are stored in the Control Hub app's shared preferences
 * and committed as they change. A slot with no saved value starts as Forward for
 * 0 seconds. The wheels are commanded at a fixed power with no teleop speed scale,
 * so a max-speed trim does not change how far a timed segment travels.
 * Shoot fires pollen and waits until that cycle finishes. The wait uses the saved
 * shooter timings. Pause waits with the wheels stopped.
 * Motors and both shooters are stopped when the route ends or the opmode is stopped.
 * Selecting this OpMode also preselects Flower Teleop for the driver-controlled period.
 */
@Autonomous(name = "Basic Auto", group = "Auto", preselectTeleOp = "Flower Teleop")
public class BasicAutoMode extends LinearOpMode {

    private static final String PREFS_NAME = "basic_auto";
    private static final int MOVE_COUNT = 10;
    private static final int ALLIANCE_SELECTION = -1;
    private static final int NO_SELECTION = -2;

    private static final double INITIAL_SECONDS = 0.0;
    private static final double MIN_SECONDS = 0.0;
    private static final double MAX_SECONDS = 10.0;
    private static final double TIME_CHANGE_PER_SECOND = 0.1;
    private static final double DRIVE_POWER = 0.6;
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
            addRouteTelemetry(route, NO_SELECTION);
            telemetry.update();

            waitForStart();

            if (opModeIsActive()) {
                runRoute(drive, shooters, route);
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
        int selected = ALLIANCE_SELECTION;
        boolean editingUnlocked = false;
        boolean ignoreCrossUntilRelease = false;
        double triangleHoldSeconds = 0;
        double crossHoldSeconds = 0;
        ElapsedTime loopTimer = new ElapsedTime();

        while (!isStopRequested()) {
            double loopSeconds = loopTimer.seconds();
            loopTimer.reset();

            if (!editingUnlocked) {
                if (gamepad1.triangle) {
                    triangleHoldSeconds += loopSeconds;
                    if (triangleHoldSeconds >= HOLD_SECONDS) {
                        editingUnlocked = true;
                        triangleHoldSeconds = 0;
                        // The press that started this hold stays stored until read.
                        // Clear it so it cannot be mistaken for a later command.
                        gamepad1.triangleWasPressed();
                        // A D-pad press from before editing must not change the route on entry.
                        gamepad1.dpadUpWasPressed();
                        gamepad1.dpadDownWasPressed();
                        gamepad1.dpadLeftWasPressed();
                        gamepad1.dpadRightWasPressed();
                    }
                } else {
                    triangleHoldSeconds = 0;
                }
            }

            if (gamepad1.dpadUpWasPressed()) {
                selected = adjacentSelection(selected, -1);
            } else if (gamepad1.dpadDownWasPressed()) {
                selected = adjacentSelection(selected, 1);
            }

            boolean actionLeft = gamepad1.dpadLeftWasPressed();
            boolean actionRight = gamepad1.dpadRightWasPressed();
            if (editingUnlocked && selected >= 0) {
                if (actionLeft) {
                    route.cycle(preferences, selected, -1);
                } else if (actionRight) {
                    route.cycle(preferences, selected, 1);
                }
            }

            if (selected == ALLIANCE_SELECTION) {
                if (gamepad1.right_stick_y < -STICK_DEADZONE) {
                    route.alliance = Alliance.BLUE;
                } else if (gamepad1.right_stick_y > STICK_DEADZONE) {
                    route.alliance = Alliance.RED;
                }
            } else if (editingUnlocked) {
                route.adjustTime(preferences, selected, stickDelta(gamepad1.right_stick_y, loopSeconds));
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
            telemetry.addData("Editing", editingUnlocked ? "unlocked" : "hold Triangle 3s");
            if (!editingUnlocked && triangleHoldSeconds > 0) {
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

    private void addRouteTelemetry(Route route, int selected) {
        String alliance = route.alliance == null ? "not selected" : route.alliance.label();
        telemetry.addData("Alliance", marked(selected == ALLIANCE_SELECTION, alliance));
        for (int index = 0; index < MOVE_COUNT; index++) {
            telemetry.addData(Integer.toString(index + 1),
                    marked(selected == index, describe(route.moves[index])));
        }
    }

    private void runRoute(MecanumDrive drive, Shooters shooters, Route route) {
        for (int index = 0; index < MOVE_COUNT && opModeIsActive(); index++) {
            Move move = route.moves[index];
            String label = (index + 1) + " " + move.action.label();
            if (move.action == Action.SHOOT) {
                shootUntilDone(drive, shooters, route, label);
            } else if (move.action == Action.PAUSE) {
                holdFor(drive, shooters, route, move.seconds, label);
            } else {
                driveFor(drive, shooters, route, move.action.axial, move.action.lateral, move.seconds, label);
            }
        }
    }

    private void driveFor(
            MecanumDrive drive,
            Shooters shooters,
            Route route,
            double axial,
            double lateral,
            double seconds,
            String label) {
        if (seconds <= 0 || !opModeIsActive()) {
            return;
        }
        ElapsedTime timer = new ElapsedTime();
        ElapsedTime loopTimer = new ElapsedTime();
        drive.driveUnscaled(axial, lateral, 0);
        while (opModeIsActive() && timer.seconds() < seconds) {
            double loopSeconds = loopTimer.seconds();
            loopTimer.reset();
            shooters.update(loopSeconds);
            showPath(route, label, timer.seconds(), seconds);
        }
        drive.stop();
    }

    private void holdFor(
            MecanumDrive drive,
            Shooters shooters,
            Route route,
            double seconds,
            String label) {
        if (seconds <= 0 || !opModeIsActive()) {
            return;
        }
        drive.stop();
        ElapsedTime timer = new ElapsedTime();
        ElapsedTime loopTimer = new ElapsedTime();
        while (opModeIsActive() && timer.seconds() < seconds) {
            double loopSeconds = loopTimer.seconds();
            loopTimer.reset();
            shooters.update(loopSeconds);
            showPath(route, label, timer.seconds(), seconds);
        }
    }

    private void shootUntilDone(MecanumDrive drive, Shooters shooters, Route route, String label) {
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
            telemetry.addData("Status", label);
            telemetry.addData("Alliance", route.alliance.label());
            telemetry.addData("Pollen", shooters.pollenStatus());
            telemetry.update();
        }
    }

    private void showPath(Route route, String label, double elapsed, double seconds) {
        telemetry.clear();
        telemetry.addData("Status", label);
        telemetry.addData("Alliance", route.alliance.label());
        telemetry.addData("Path", "%4.1f / %.2f s", elapsed, seconds);
        telemetry.update();
    }

    private static int adjacentSelection(int selected, int direction) {
        int count = MOVE_COUNT + 1;
        int position = selected + 1 + direction;
        position %= count;
        if (position < 0) {
            position += count;
        }
        return position - 1;
    }

    private static String marked(boolean selected, String value) {
        if (selected) {
            return "> " + value;
        }
        return value;
    }

    private static String describe(Move move) {
        if (move.action == Action.SHOOT) {
            return move.action.label();
        }
        return move.action.label() + "  " + formatSeconds(move.seconds);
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

    private static Action readAction(SharedPreferences preferences, String key) {
        String stored = preferences.getString(key, Action.FORWARD.name());
        try {
            return Action.valueOf(stored);
        } catch (IllegalArgumentException e) {
            return Action.FORWARD;
        }
    }

    private static double clampTime(double seconds) {
        return Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
    }

    private static String actionKey(int index) {
        return "move_" + (index + 1) + "_action";
    }

    private static String secondsKey(int index) {
        return "move_" + (index + 1) + "_seconds";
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

    private enum Action {
        FORWARD("Forward", DRIVE_POWER, 0),
        BACKWARD("Backward", -DRIVE_POWER, 0),
        LEFT("Left", 0, -DRIVE_POWER),
        RIGHT("Right", 0, DRIVE_POWER),
        PAUSE("Pause", 0, 0),
        SHOOT("Shoot", 0, 0);

        private final String label;
        private final double axial;
        private final double lateral;

        Action(String label, double axial, double lateral) {
            this.label = label;
            this.axial = axial;
            this.lateral = lateral;
        }

        private String label() {
            return label;
        }
    }

    private static final class Move {
        private Action action;
        private double seconds;
    }

    private static final class Route {
        private final Move[] moves = new Move[MOVE_COUNT];
        private Alliance alliance;

        private static Route load(SharedPreferences preferences) {
            Route route = new Route();
            for (int index = 0; index < MOVE_COUNT; index++) {
                Move move = new Move();
                move.action = readAction(preferences, actionKey(index));
                move.seconds = readSeconds(preferences, secondsKey(index));
                route.moves[index] = move;
            }
            return route;
        }

        private void cycle(SharedPreferences preferences, int index, int direction) {
            Move move = moves[index];
            Action[] actions = Action.values();
            int next = move.action.ordinal() + direction;
            if (next < 0) {
                next = actions.length - 1;
            } else if (next >= actions.length) {
                next = 0;
            }
            Action updated = actions[next];
            if (updated == move.action) {
                return;
            }
            move.action = updated;
            preferences.edit().putString(actionKey(index), updated.name()).commit();
        }

        private void adjustTime(SharedPreferences preferences, int index, double delta) {
            if (delta == 0 || moves[index].action == Action.SHOOT) {
                return;
            }
            Move move = moves[index];
            move.seconds = writeTime(preferences, secondsKey(index), move.seconds, delta);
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
