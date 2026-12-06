package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

import java.util.Locale;

/*
 * Rocks the robot from side to side around the heading where the sweep started.
 *
 * The trimmed angle is how far each side sits from that heading. The first move
 * turns clockwise by that angle. Reaching that side, or passing it, switches the
 * target to the other side. Each later move is twice the trimmed angle. An angle
 * below ARRIVE_DEGREES does not move, so the target cannot chatter.
 *
 * Power stays at one steady level for the whole swing, including the reversal.
 * Letting it grow with the remaining angle put every drive motor near full power
 * at each direction change.
 *
 * HeadingAnchor owns the IMU. This class only reads it. IMU yaw is positive
 * counterclockwise, so the clockwise side is the center heading minus the angle.
 */
public class YawSweep {

    public static final double DEGREES_CHANGE_PER_SECOND = 20;
    public static final double ARRIVE_DEGREES = 2;
    private static final double MIN_SWEEP_POWER = 0.4;
    private static final double MAX_SWEEP_POWER = 0.7;
    private static final double PASSED_LIMIT_DEGREES = 90;

    private static final String PREFS_NAME = "yaw_sweep";
    private static final String KEY_DEGREES = "degrees";
    private static final double INITIAL_DEGREES = 15;
    private static final double MIN_DEGREES = 0;
    private static final double MAX_DEGREES = 45;

    private final HeadingAnchor anchor;
    private final SharedPreferences preferences;
    private double degrees = INITIAL_DEGREES;
    private boolean sweeping = false;
    private boolean clockwise = true;
    private double centerYaw = 0;

    public YawSweep(HardwareMap hardwareMap, HeadingAnchor anchor) {
        this.anchor = anchor;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        degrees = clamp(preferences.getFloat(KEY_DEGREES, (float) INITIAL_DEGREES));
    }

    /**
     * On the first call of a hold, save the current heading and aim clockwise.
     * Later calls turn toward the current side at a steady power and switch
     * after the robot reaches it. Returns clockwise yaw power, or 0 when the
     * IMU is missing or the angle is below ARRIVE_DEGREES.
     */
    public double yawPower() {
        if (!anchor.available()) {
            sweeping = false;
            return 0;
        }
        if (!sweeping) {
            centerYaw = anchor.yawDegrees();
            clockwise = true;
            sweeping = true;
        }
        if (degrees < ARRIVE_DEGREES) {
            return 0;
        }
        double target = sideTarget();
        double error = AngleUnit.normalizeDegrees(anchor.yawDegrees() - target);
        if (reached(error)) {
            clockwise = !clockwise;
            target = sideTarget();
            error = AngleUnit.normalizeDegrees(anchor.yawDegrees() - target);
        }
        return sweepPower(error);
    }

    public void release() {
        sweeping = false;
    }

    public void adjustDegrees(double delta) {
        if (delta == 0) {
            return;
        }
        double updated = clamp(degrees + delta);
        if (updated == degrees) {
            return;
        }
        degrees = updated;
        save();
    }

    public String status() {
        if (!anchor.available()) {
            return "not configured";
        }
        if (!sweeping || degrees < ARRIVE_DEGREES) {
            return "off";
        }
        return clockwise ? "clockwise" : "counterclockwise";
    }

    public String formatDegrees() {
        return String.format(Locale.US, "%.0f deg", degrees);
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_DEGREES, (float) degrees)
                .commit();
    }

    private boolean reached(double error) {
        if (clockwise) {
            return error <= ARRIVE_DEGREES && error > -PASSED_LIMIT_DEGREES;
        }
        return error >= -ARRIVE_DEGREES && error < PASSED_LIMIT_DEGREES;
    }

    private double sweepPower(double error) {
        double magnitude = Math.min(
                MAX_SWEEP_POWER,
                Math.max(MIN_SWEEP_POWER, HeadingAnchor.YAW_GAIN_PER_DEGREE * degrees));
        if (error == 0) {
            return clockwise ? magnitude : -magnitude;
        }
        return Math.copySign(magnitude, error);
    }

    private double sideTarget() {
        double offset = clockwise ? -degrees : degrees;
        return centerYaw + offset;
    }

    private static double clamp(double value) {
        return Math.max(MIN_DEGREES, Math.min(MAX_DEGREES, value));
    }
}
