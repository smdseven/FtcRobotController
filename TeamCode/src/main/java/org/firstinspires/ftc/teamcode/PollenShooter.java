package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import java.util.Locale;

/*
 * Pollen flywheel and the gate that lets pollen into it.
 *
 * pollen_flywheel is the goBILDA 6000 RPM motor. Its encoder plugs into the
 * encoder port beside that motor. pollen_gate is the positional servo that
 * blocks or opens the path into the wheel.
 *
 * Call setFeeding(true) while the shot control is held. update() commands the
 * saved flywheel RPM, and moves the gate to its open position only after the
 * measured RPM is within tolerance. setFeeding(false) closes the gate
 * immediately and commands the flywheel to zero. A saved target of 0 never
 * opens the gate.
 *
 * If the flywheel or the gate moves the wrong way on the first test, flip its
 * direction below. The RPM and both gate positions are stored on the Control
 * Hub and committed as they change.
 */
public class PollenShooter {

    public static final String FLYWHEEL_NAME = "pollen_flywheel";
    public static final String GATE_NAME = "pollen_gate";
    public static final double TICKS_PER_REVOLUTION = 28.0;
    public static final double RPM_TOLERANCE = 100.0;
    public static final double RPM_CHANGE_PER_SECOND = 300.0;
    public static final double POWER_CHANGE_PER_SECOND = 0.20;
    public static final double POSITION_CHANGE_PER_SECOND = 0.20;
    public static final double MAX_RPM = 6000.0;

    private static final String PREFS_NAME = "pollen_shooter";
    private static final String KEY_RPM = "rpm";
    private static final String KEY_CLOSED = "gate_closed";
    private static final String KEY_OPEN = "gate_open";
    private static final double INITIAL_RPM = 3000.0;
    private static final double INITIAL_CLOSED = 0.20;
    private static final double INITIAL_OPEN = 0.80;
    private static final DcMotor.Direction FLYWHEEL_DIRECTION = DcMotor.Direction.FORWARD;
    private static final Servo.Direction GATE_DIRECTION = Servo.Direction.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private DcMotorEx flywheel = null;
    private Servo gate = null;
    private double targetRpm = INITIAL_RPM;
    private double closed = INITIAL_CLOSED;
    private double open = INITIAL_OPEN;
    private boolean feeding = false;
    private boolean previewOpen = false;
    private boolean previewClosed = false;

    public PollenShooter(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        init(null);
    }

    /**
     * Same setup as {@link #init()}. When currents is not null, the flywheel is
     * registered for Flower Teleop current telemetry.
     */
    public void init(MotorCurrents currents) {
        targetRpm = clamp(preferences.getFloat(KEY_RPM, (float) INITIAL_RPM), 0, MAX_RPM);
        closed = clamp(preferences.getFloat(KEY_CLOSED, (float) INITIAL_CLOSED), 0, 1);
        open = clamp(preferences.getFloat(KEY_OPEN, (float) INITIAL_OPEN), 0, 1);

        flywheel = hardwareMap.get(DcMotorEx.class, FLYWHEEL_NAME);
        flywheel.setDirection(FLYWHEEL_DIRECTION);
        flywheel.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        gate = hardwareMap.get(Servo.class, GATE_NAME);
        gate.setDirection(GATE_DIRECTION);
        if (currents != null) {
            currents.addMechanism("flywheel", flywheel);
        }
        stop();
    }

    public void setFeeding(boolean feeding) {
        this.feeding = feeding;
    }

    /**
     * While trim is editing one gate endpoint, the servo moves there. Passing
     * both false returns it to the shot sequence.
     */
    public void setGatePreview(boolean showOpen, boolean showClosed) {
        previewOpen = showOpen;
        previewClosed = showClosed;
    }

    public void update() {
        if (!feeding || targetRpm <= 0) {
            flywheel.setVelocity(0);
        } else {
            flywheel.setVelocity(ticksPerSecond(targetRpm));
        }
        applyGate();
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

    public void adjustClosed(double delta) {
        closed = adjustPosition(closed, delta, KEY_CLOSED);
    }

    public void adjustOpen(double delta) {
        open = adjustPosition(open, delta, KEY_OPEN);
    }

    public double getTargetRpm() {
        return targetRpm;
    }

    public double getMeasuredRpm() {
        double ticksPerSecond = flywheel.getVelocity();
        return ticksPerSecond / TICKS_PER_REVOLUTION * 60.0;
    }

    public String gateStatus() {
        if (previewOpen) {
            return "open";
        }
        if (previewClosed) {
            return "closed";
        }
        if (!feeding || targetRpm <= 0) {
            return "closed";
        }
        if (atSpeed()) {
            return "open";
        }
        return "waiting";
    }

    public String formatRpm() {
        return String.format(Locale.US, "%.0f rpm", targetRpm);
    }

    public String formatClosed() {
        return String.format(Locale.US, "%.2f", closed);
    }

    public String formatOpen() {
        return String.format(Locale.US, "%.2f", open);
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_RPM, (float) targetRpm)
                .putFloat(KEY_CLOSED, (float) closed)
                .putFloat(KEY_OPEN, (float) open)
                .commit();
    }

    private void applyGate() {
        if (previewOpen) {
            gate.setPosition(open);
        } else if (previewClosed) {
            gate.setPosition(closed);
        } else if (feeding && targetRpm > 0 && atSpeed()) {
            gate.setPosition(open);
        } else {
            gate.setPosition(closed);
        }
    }

    private boolean atSpeed() {
        return Math.abs(getMeasuredRpm() - targetRpm) <= RPM_TOLERANCE;
    }

    private double adjustPosition(double current, double delta, String key) {
        if (delta == 0) {
            return current;
        }
        double updated = clamp(current + delta, 0, 1);
        if (updated == current) {
            return current;
        }
        preferences.edit().putFloat(key, (float) updated).commit();
        applyGate();
        return updated;
    }

    private static double ticksPerSecond(double rpm) {
        return rpm / 60.0 * TICKS_PER_REVOLUTION;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
