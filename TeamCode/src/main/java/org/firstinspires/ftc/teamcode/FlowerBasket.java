package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.ElapsedTime;

import java.util.Locale;

/*
 * Viper slide and the gate at the top of it.
 *
 * flower_slide is the goBILDA 312 RPM motor with its encoder plugged into the
 * encoder port beside that motor. One rotation is 537.7 encoder ticks. Init treats
 * the current position as fully down, so the slide must start down. flower_gate
 * is the servo on top of the slide.
 *
 * requestRaised(true) drives the slide to the saved number of rotations and opens
 * the gate after it arrives. requestRaised(false) closes the gate, waits for it to
 * finish, then returns the slide to zero. A new request replaces one that is still
 * moving. Call update() once per loop.
 *
 * SLIDE_DIRECTION is REVERSE so a positive rotation raises the slide.
 * Rotations and both gate positions are stored on the Control Hub and committed
 * as they change.
 */
public class FlowerBasket {

    public static final String SLIDE_NAME = "flower_slide";
    public static final String GATE_NAME = "flower_gate";
    public static final double TICKS_PER_REVOLUTION = 537.7;
    public static final double ROTATION_CHANGE_PER_SECOND = 1.0;
    public static final double POSITION_CHANGE_PER_SECOND = 0.20;
    public static final double MAX_ROTATIONS = 30.0;
    public static final double GATE_CLOSE_SECONDS = 0.3;

    private static final String PREFS_NAME = "flower_basket";
    private static final String KEY_ROTATIONS = "rotations";
    private static final String KEY_CLOSED = "closed";
    private static final String KEY_OPEN = "open";
    private static final double INITIAL_ROTATIONS = 3.0;
    private static final double INITIAL_CLOSED = 0.20;
    private static final double INITIAL_OPEN = 0.80;
    private static final double SLIDE_POWER = 0.6;
    private static final int POSITION_TOLERANCE_TICKS = 30;
    private static final DcMotor.Direction SLIDE_DIRECTION = DcMotor.Direction.REVERSE;
    private static final Servo.Direction GATE_DIRECTION = Servo.Direction.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private final ElapsedTime closeTimer = new ElapsedTime();
    private DcMotor slide = null;
    private Servo gate = null;
    private double rotations = INITIAL_ROTATIONS;
    private double closed = INITIAL_CLOSED;
    private double open = INITIAL_OPEN;
    private boolean wantRaised = false;
    private boolean previewOpen = false;
    private boolean previewClosed = false;
    private Phase phase = Phase.LOWERED;

    public FlowerBasket(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        rotations = clamp(preferences.getFloat(KEY_ROTATIONS, (float) INITIAL_ROTATIONS), 0, MAX_ROTATIONS);
        closed = clamp(preferences.getFloat(KEY_CLOSED, (float) INITIAL_CLOSED), 0, 1);
        open = clamp(preferences.getFloat(KEY_OPEN, (float) INITIAL_OPEN), 0, 1);

        slide = hardwareMap.get(DcMotor.class, SLIDE_NAME);
        slide.setDirection(SLIDE_DIRECTION);
        slide.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        slide.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        slide.setTargetPosition(0);
        slide.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        slide.setPower(SLIDE_POWER);

        gate = hardwareMap.get(Servo.class, GATE_NAME);
        gate.setDirection(GATE_DIRECTION);
        wantRaised = false;
        phase = Phase.LOWERED;
        gate.setPosition(closed);
    }

    public void requestRaised(boolean raised) {
        if (raised == wantRaised) {
            return;
        }
        wantRaised = raised;
        if (raised) {
            phase = Phase.RAISING;
        } else {
            phase = Phase.CLOSING;
            closeTimer.reset();
        }
    }

    /**
     * While trim is editing one gate endpoint, the servo moves there even if the
     * slide is down. Passing both false returns the gate to the raise sequence.
     */
    public void setGatePreview(boolean showOpen, boolean showClosed) {
        previewOpen = showOpen;
        previewClosed = showClosed;
    }

    public void update() {
        if (wantRaised) {
            commandSlide(targetTicks());
            if (atTicks(targetTicks())) {
                phase = Phase.RAISED;
                applyGate(open);
            } else {
                phase = Phase.RAISING;
                applyGate(closed);
            }
            return;
        }

        applyGate(closed);
        if (phase == Phase.CLOSING && closeTimer.seconds() < GATE_CLOSE_SECONDS) {
            return;
        }
        commandSlide(0);
        phase = atTicks(0) ? Phase.LOWERED : Phase.LOWERING;
    }

    public void stop() {
        slide.setPower(0);
    }

    public void adjustRotations(double delta) {
        if (delta == 0) {
            return;
        }
        double updated = clamp(rotations + delta, 0, MAX_ROTATIONS);
        if (updated == rotations) {
            return;
        }
        rotations = updated;
        save();
    }

    public void adjustClosed(double delta) {
        closed = adjustPosition(closed, delta, KEY_CLOSED);
    }

    public void adjustOpen(double delta) {
        open = adjustPosition(open, delta, KEY_OPEN);
    }

    public double getRotations() {
        return rotations;
    }

    public String status() {
        if (phase == Phase.RAISING) {
            return "raising";
        }
        if (phase == Phase.RAISED) {
            return "raised";
        }
        if (phase == Phase.CLOSING) {
            return "closing";
        }
        if (phase == Phase.LOWERING) {
            return "lowering";
        }
        return "lowered";
    }

    public String formatRotations() {
        return String.format(Locale.US, "%.1f turns", rotations);
    }

    public String formatClosed() {
        return String.format(Locale.US, "%.2f", closed);
    }

    public String formatOpen() {
        return String.format(Locale.US, "%.2f", open);
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_ROTATIONS, (float) rotations)
                .putFloat(KEY_CLOSED, (float) closed)
                .putFloat(KEY_OPEN, (float) open)
                .commit();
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
        return updated;
    }

    private void applyGate(double sequencePosition) {
        if (previewOpen) {
            gate.setPosition(open);
        } else if (previewClosed) {
            gate.setPosition(closed);
        } else {
            gate.setPosition(sequencePosition);
        }
    }

    private void commandSlide(int ticks) {
        slide.setTargetPosition(ticks);
        slide.setPower(SLIDE_POWER);
    }

    private int targetTicks() {
        return (int) Math.round(rotations * TICKS_PER_REVOLUTION);
    }

    private boolean atTicks(int ticks) {
        return Math.abs(slide.getCurrentPosition() - ticks) <= POSITION_TOLERANCE_TICKS;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private enum Phase {
        LOWERED,
        RAISING,
        RAISED,
        CLOSING,
        LOWERING
    }
}
