package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.HardwareMap;

/*
 * Shared mecanum drive for every OpMode.
 *
 * The Driver Hub configuration assigns each motor port to a name. This class is the
 * one place those names are written down. Teleop and autonomous both call init(), so
 * they use the same ports, the same directions, and the same wheel math.
 *
 * When a sensor is added, give it a name in the Driver Hub configuration and look it
 * up here. Do not repeat hardwareMap.get in each OpMode.
 *
 * After the wheel powers are mixed, teleop scales all four motors by a saved
 * percentage. drive() uses the max-speed percentage. The slow overload uses the
 * slow-speed percentage by itself. driveUnscaled() applies no percentage, so a
 * timed autonomous path does not change length when those trims change. The two
 * percentages are stored in the Control Hub app's shared preferences, read in
 * init(), and committed as soon as they change. They affect Match Teleop only.
 */
public class MecanumDrive {

    public static final String FRONT_LEFT = "front_left_drive";
    public static final String BACK_LEFT = "back_left_drive";
    public static final String FRONT_RIGHT = "front_right_drive";
    public static final String BACK_RIGHT = "back_right_drive";

    private static final String PREFS_NAME = "drive_trim";
    private static final String KEY_MAX = "max";
    private static final String KEY_SLOW = "slow";
    private static final double INITIAL_MAX = 1.0;
    private static final double INITIAL_SLOW = 0.30;

    private DcMotor frontLeftDrive = null;
    private DcMotor backLeftDrive = null;
    private DcMotor frontRightDrive = null;
    private DcMotor backRightDrive = null;
    private boolean allowMissing = false;
    private double maxScale = INITIAL_MAX;
    private double slowScale = INITIAL_SLOW;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;

    public MecanumDrive(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        loadScales();
        frontLeftDrive = require(FRONT_LEFT, DcMotor.Direction.REVERSE);
        backLeftDrive = require(BACK_LEFT, DcMotor.Direction.REVERSE);
        frontRightDrive = require(FRONT_RIGHT, DcMotor.Direction.FORWARD);
        backRightDrive = require(BACK_RIGHT, DcMotor.Direction.FORWARD);
        stop();
    }

    /**
     * Experimental Teleop uses this so a motor that is absent from the configuration,
     * or that fails while it is claimed, is left unused. Match Teleop and autonomous
     * call {@link #init()} and still stop when a drive motor is missing.
     */
    public void initAllowingMissing() {
        allowMissing = true;
        loadScales();
        frontLeftDrive = accept(FRONT_LEFT, DcMotor.Direction.REVERSE);
        backLeftDrive = accept(BACK_LEFT, DcMotor.Direction.REVERSE);
        frontRightDrive = accept(FRONT_RIGHT, DcMotor.Direction.FORWARD);
        backRightDrive = accept(BACK_RIGHT, DcMotor.Direction.FORWARD);
        stop();
    }

    public String missingDevices() {
        StringBuilder missing = new StringBuilder();
        appendMissing(missing, FRONT_LEFT, frontLeftDrive);
        appendMissing(missing, BACK_LEFT, backLeftDrive);
        appendMissing(missing, FRONT_RIGHT, frontRightDrive);
        appendMissing(missing, BACK_RIGHT, backRightDrive);
        return missing.toString();
    }

    private void loadScales() {
        maxScale = clamp(preferences.getFloat(KEY_MAX, (float) INITIAL_MAX));
        slowScale = clamp(preferences.getFloat(KEY_SLOW, (float) INITIAL_SLOW));
    }

    private DcMotor require(String name, DcMotor.Direction direction) {
        DcMotor motor = hardwareMap.get(DcMotor.class, name);
        configure(motor, direction);
        return motor;
    }

    private DcMotor accept(String name, DcMotor.Direction direction) {
        try {
            DcMotor motor = hardwareMap.tryGet(DcMotor.class, name);
            if (motor == null) {
                return null;
            }
            configure(motor, direction);
            return motor;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void configure(DcMotor motor, DcMotor.Direction direction) {
        // Left motors are reversed so a positive power drives the robot forward.
        // If a wheel spins the wrong way on the first test, flip that motor here.
        motor.setDirection(direction);
        motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        motor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
    }

    /**
     * Drive using three requests, each from -1.0 to 1.0, then the max-speed percentage.
     * axial: forward is positive. lateral: right is positive. yaw: clockwise is positive.
     */
    public void drive(double axial, double lateral, double yaw) {
        drive(axial, lateral, yaw, false);
    }

    /**
     * Same wheel mix as {@link #drive(double, double, double)}. When slow is true, the
     * slow-speed percentage is the only scale. The max-speed percentage is not applied.
     */
    public void drive(double axial, double lateral, double yaw, boolean slow) {
        applyMixedPower(axial, lateral, yaw, slow ? slowScale : maxScale);
    }

    /**
     * Same wheel mix as {@link #drive(double, double, double)}, with no max or slow
     * percentage. Timed autonomous uses this so a teleop speed trim does not change
     * how far the robot travels.
     * axial: forward is positive. lateral: right is positive. yaw: clockwise is positive.
     */
    public void driveUnscaled(double axial, double lateral, double yaw) {
        applyMixedPower(axial, lateral, yaw, 1.0);
    }

    private void applyMixedPower(double axial, double lateral, double yaw, double scale) {
        double frontLeftPower = axial + lateral + yaw;
        double frontRightPower = axial - lateral - yaw;
        double backLeftPower = axial - lateral + yaw;
        double backRightPower = axial + lateral - yaw;

        double max = Math.max(Math.abs(frontLeftPower), Math.abs(frontRightPower));
        max = Math.max(max, Math.abs(backLeftPower));
        max = Math.max(max, Math.abs(backRightPower));
        if (max > 1.0) {
            frontLeftPower /= max;
            frontRightPower /= max;
            backLeftPower /= max;
            backRightPower /= max;
        }

        command(frontLeftDrive, frontLeftPower * scale);
        command(frontRightDrive, frontRightPower * scale);
        command(backLeftDrive, backLeftPower * scale);
        command(backRightDrive, backRightPower * scale);
    }

    private void command(DcMotor motor, double power) {
        if (motor == null) {
            return;
        }
        try {
            motor.setPower(power);
        } catch (RuntimeException e) {
            if (!allowMissing) {
                throw e;
            }
            forget(motor);
        }
    }

    private void forget(DcMotor motor) {
        if (motor == frontLeftDrive) {
            frontLeftDrive = null;
        } else if (motor == backLeftDrive) {
            backLeftDrive = null;
        } else if (motor == frontRightDrive) {
            frontRightDrive = null;
        } else if (motor == backRightDrive) {
            backRightDrive = null;
        }
    }

    private static void appendMissing(StringBuilder missing, String name, DcMotor motor) {
        if (motor != null) {
            return;
        }
        if (missing.length() > 0) {
            missing.append(", ");
        }
        missing.append(name);
    }

    public void adjustMax(double delta) {
        double updated = change(maxScale, delta);
        if (updated == maxScale) {
            return;
        }
        maxScale = updated;
        save();
    }

    public void adjustSlow(double delta) {
        double updated = change(slowScale, delta);
        if (updated == slowScale) {
            return;
        }
        slowScale = updated;
        save();
    }

    public double getMaxScale() {
        return maxScale;
    }

    public double getSlowScale() {
        return slowScale;
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_MAX, (float) maxScale)
                .putFloat(KEY_SLOW, (float) slowScale)
                .commit();
    }

    public void stop() {
        drive(0, 0, 0);
    }

    private static double change(double current, double delta) {
        if (delta == 0) {
            return current;
        }
        return clamp(current + delta);
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
