package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;

import java.util.Locale;

/*
 * Pollen flywheel and the motor that feeds pollen into it.
 *
 * pollen_flywheel is the goBILDA 6000 RPM motor. Its encoder plugs into the
 * encoder port beside that motor. pollen_feed is the goBILDA 435 RPM motor and
 * runs at a saved power, without using an encoder.
 *
 * Call setFeeding(true) while the operator holds the shot control. update()
 * commands the saved flywheel RPM, and runs the feed motor only after the
 * measured RPM is within tolerance. setFeeding(false) stops the feed immediately
 * and commands the flywheel to zero. A saved target of 0 never runs the feed.
 *
 * If a motor spins the wrong way on the first test, flip its direction below.
 * The RPM and feed power are stored on the Control Hub and committed as they change.
 */
public class PollenShooter {

    public static final String FLYWHEEL_NAME = "pollen_flywheel";
    public static final String FEED_NAME = "pollen_feed";
    public static final double TICKS_PER_REVOLUTION = 28.0;
    public static final double RPM_TOLERANCE = 100.0;
    public static final double RPM_CHANGE_PER_SECOND = 300.0;
    public static final double POWER_CHANGE_PER_SECOND = 0.20;
    public static final double MAX_RPM = 6000.0;

    private static final String PREFS_NAME = "pollen_shooter";
    private static final String KEY_RPM = "rpm";
    private static final String KEY_FEED = "feed";
    private static final double INITIAL_RPM = 3000.0;
    private static final double INITIAL_FEED_POWER = 0.5;
    private static final DcMotor.Direction FLYWHEEL_DIRECTION = DcMotor.Direction.FORWARD;
    private static final DcMotor.Direction FEED_DIRECTION = DcMotor.Direction.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private DcMotorEx flywheel = null;
    private DcMotor feed = null;
    private double targetRpm = INITIAL_RPM;
    private double feedPower = INITIAL_FEED_POWER;
    private boolean feeding = false;

    public PollenShooter(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        targetRpm = clamp(preferences.getFloat(KEY_RPM, (float) INITIAL_RPM), 0, MAX_RPM);
        feedPower = clamp(preferences.getFloat(KEY_FEED, (float) INITIAL_FEED_POWER), 0, 1);

        flywheel = hardwareMap.get(DcMotorEx.class, FLYWHEEL_NAME);
        flywheel.setDirection(FLYWHEEL_DIRECTION);
        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        feed = hardwareMap.get(DcMotor.class, FEED_NAME);
        feed.setDirection(FEED_DIRECTION);
        feed.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        feed.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        stop();
    }

    public void setFeeding(boolean feeding) {
        this.feeding = feeding;
    }

    public void update() {
        if (!feeding || targetRpm <= 0) {
            flywheel.setVelocity(0);
            feed.setPower(0);
            return;
        }
        flywheel.setVelocity(ticksPerSecond(targetRpm));
        if (Math.abs(getMeasuredRpm() - targetRpm) <= RPM_TOLERANCE) {
            feed.setPower(feedPower);
        } else {
            feed.setPower(0);
        }
    }

    public void stop() {
        feeding = false;
        update();
    }

    public void adjustRpm(double delta) {
        if (delta == 0) {
            return;
        }
        double updated = clamp(targetRpm + delta, 0, MAX_RPM);
        if (updated == targetRpm) {
            return;
        }
        targetRpm = updated;
        save();
    }

    public void adjustFeedPower(double delta) {
        if (delta == 0) {
            return;
        }
        double updated = clamp(feedPower + delta, 0, 1);
        if (updated == feedPower) {
            return;
        }
        feedPower = updated;
        save();
    }

    public double getTargetRpm() {
        return targetRpm;
    }

    public double getMeasuredRpm() {
        double ticksPerSecond = flywheel.getVelocity();
        return ticksPerSecond / TICKS_PER_REVOLUTION * 60.0;
    }

    public double getFeedPower() {
        return feedPower;
    }

    public String feedStatus() {
        if (!feeding || targetRpm <= 0) {
            return "off";
        }
        if (Math.abs(getMeasuredRpm() - targetRpm) <= RPM_TOLERANCE) {
            return "feeding";
        }
        return "waiting";
    }

    public String formatRpm() {
        return String.format(Locale.US, "%.0f rpm", targetRpm);
    }

    public String formatFeedPower() {
        return Math.round(feedPower * 100) + "%";
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_RPM, (float) targetRpm)
                .putFloat(KEY_FEED, (float) feedPower)
                .commit();
    }

    private static double ticksPerSecond(double rpm) {
        return rpm / 60.0 * TICKS_PER_REVOLUTION;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
