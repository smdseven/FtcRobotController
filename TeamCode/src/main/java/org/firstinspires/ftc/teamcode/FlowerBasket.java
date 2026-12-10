package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.navigation.CurrentUnit;

import java.util.Locale;

/*
 * Viper slide and the gate at the top of it.
 *
 * flower_slide is the goBILDA 312 RPM motor with its encoder plugged into the
 * encoder port beside that motor. One rotation is 537.7 encoder ticks. Init
 * treats the current position as zero, so the slide must start down.
 * flower_gate is the servo on top of the slide.
 *
 * Raise and lower are distances, not positions. requestRaised(true) drives the
 * saved number of raise turns up from wherever the slide is, and opens the gate
 * only after that travel finishes. requestRaised(false) closes the gate, waits
 * for it to finish, then drives the saved number of lower turns down from
 * wherever the slide is then. The turn count is captured when the move starts,
 * so a trim change applies to the next press. A new press replaces a move that
 * is still running. After a raise finishes, the motor keeps holding that
 * encoder position until a lower is requested, including while the gate closes.
 * A finished lower sets power to zero and closes the gate. Brake mode alone
 * cannot hold the raised carriage against its weight.
 *
 * toggleGate() opens or closes the gate only while the slide is sitting down,
 * so nectar can be dumped without a raise. A raise or a finished lower clears
 * that choice and the normal sequence takes over.
 *
 * There is no limit switch. If the motor stays at or above the current alert
 * for OVERCURRENT_SECONDS, power goes to zero. A lower that stalls is treated
 * as down. A raise that stalls keeps the gate closed and reports stalled.
 * Calls are ignored until releaseControls(), so a held button cannot start
 * another move into the stop.
 *
 * SLIDE_DIRECTION is REVERSE so a positive rotation raises the slide.
 * Turn counts, speed, and both gate positions are stored on the Control Hub
 * and committed as they change. A raise count saved as a position is kept,
 * because that number was already the upward travel. The old lower position
 * is not, because zero meant the encoder origin.
 */
public class FlowerBasket {

    public static final String SLIDE_NAME = "flower_slide";
    public static final String GATE_NAME = "flower_gate";
    public static final double TICKS_PER_REVOLUTION = 537.7;
    public static final double ROTATION_CHANGE_PER_SECOND = 1.0;
    public static final double POSITION_CHANGE_PER_SECOND = 0.20;
    public static final double MAX_ROTATIONS = 30.0;
    public static final double GATE_CLOSE_SECONDS = 0.3;
    public static final double OVERCURRENT_SECONDS = 0.15;

    private static final String PREFS_NAME = "flower_basket";
    private static final String KEY_ROTATIONS = "rotations";
    private static final String KEY_RAISE = "raise_rotations";
    private static final String KEY_LOWER_TURNS = "lower_turns";
    private static final String KEY_SPEED = "speed";
    private static final String KEY_CLOSED = "closed";
    private static final String KEY_OPEN = "open";
    private static final double INITIAL_RAISE = 3.0;
    private static final double INITIAL_LOWER_TURNS = 3.0;
    private static final double INITIAL_SPEED = 0.6;
    private static final double INITIAL_CLOSED = 0.20;
    private static final double INITIAL_OPEN = 0.80;
    private static final int POSITION_TOLERANCE_TICKS = 30;
    private static final DcMotor.Direction SLIDE_DIRECTION = DcMotor.Direction.REVERSE;
    private static final Servo.Direction GATE_DIRECTION = Servo.Direction.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private final ElapsedTime closeTimer = new ElapsedTime();
    private final ElapsedTime overTimer = new ElapsedTime();
    private DcMotorEx slide = null;
    private Servo gate = null;
    private double raiseRotations = INITIAL_RAISE;
    private double lowerRotations = INITIAL_LOWER_TURNS;
    private double slideSpeed = INITIAL_SPEED;
    private double closed = INITIAL_CLOSED;
    private double open = INITIAL_OPEN;
    private double moveTurns = INITIAL_LOWER_TURNS;
    private int moveTarget = 0;
    private boolean wantRaised = false;
    private boolean commandLatched = false;
    private boolean awaitingRelease = false;
    private boolean retryAfterRelease = false;
    private boolean overActive = false;
    private boolean previewOpen = false;
    private boolean previewClosed = false;
    private boolean dumpOpen = false;
    private Phase phase = Phase.LOWERED;

    public FlowerBasket(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        init(null);
    }

    /**
     * Same setup as {@link #init()}. When currents is not null, the slide motor
     * is registered for Flower Teleop current telemetry.
     */
    public void init(MotorCurrents currents) {
        float legacyRaise = preferences.getFloat(KEY_ROTATIONS, (float) INITIAL_RAISE);
        raiseRotations = clamp(preferences.getFloat(KEY_RAISE, legacyRaise), 0, MAX_ROTATIONS);
        lowerRotations = clamp(preferences.getFloat(KEY_LOWER_TURNS, (float) INITIAL_LOWER_TURNS), 0, MAX_ROTATIONS);
        slideSpeed = clamp(preferences.getFloat(KEY_SPEED, (float) INITIAL_SPEED), 0, 1);
        closed = clamp(preferences.getFloat(KEY_CLOSED, (float) INITIAL_CLOSED), 0, 1);
        open = clamp(preferences.getFloat(KEY_OPEN, (float) INITIAL_OPEN), 0, 1);

        slide = hardwareMap.get(DcMotorEx.class, SLIDE_NAME);
        slide.setDirection(SLIDE_DIRECTION);
        slide.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        slide.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        slide.setTargetPosition(0);
        slide.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        slide.setPower(0);
        slide.setCurrentAlert(MotorCurrents.ALERT_AMPS, CurrentUnit.AMPS);
        if (currents != null) {
            currents.addMechanism("slide", slide);
        }

        gate = hardwareMap.get(Servo.class, GATE_NAME);
        gate.setDirection(GATE_DIRECTION);
        wantRaised = false;
        phase = Phase.LOWERED;
        gate.setPosition(closed);
    }

    /**
     * Start a raise or a lower. A held call does not restart the move. A call
     * after {@link #releaseControls()} replaces a move that is still running.
     * Ignored until that release when the motor has just been stopped for
     * overcurrent.
     */
    public void requestRaised(boolean raised) {
        if (awaitingRelease) {
            return;
        }
        if (commandLatched && raised == wantRaised) {
            return;
        }
        if (!retryAfterRelease && raised == wantRaised && settled()) {
            commandLatched = true;
            return;
        }
        commandLatched = true;
        if (raised) {
            startRaise();
        } else {
            startLower();
        }
    }

    /**
     * Both basket buttons are released. The next press may start a new travel,
     * including after an overcurrent stop.
     */
    public void releaseControls() {
        commandLatched = false;
        awaitingRelease = false;
    }

    /**
     * While trim is editing one gate endpoint, the servo moves there even if the
     * slide is down. Passing both false returns the gate to the raise sequence.
     */
    public void setGatePreview(boolean showOpen, boolean showClosed) {
        previewOpen = showOpen;
        previewClosed = showClosed;
    }

    /**
     * Open or close the gate while the basket is sitting down. Ignored while the
     * slide is moving, raised, or stalled. A later raise or finished lower
     * closes it again.
     */
    public void toggleGate() {
        if (phase != Phase.LOWERED) {
            return;
        }
        dumpOpen = !dumpOpen;
    }

    public void update() {
        if (phase == Phase.CLOSING && closeTimer.seconds() >= GATE_CLOSE_SECONDS) {
            moveTarget = slide.getCurrentPosition() - ticksFor(moveTurns);
            overActive = false;
            phase = Phase.LOWERING;
        }

        if (phase == Phase.RAISING || phase == Phase.LOWERING) {
            if (stallTrip()) {
                failStall();
            } else {
                commandSlide(moveTarget);
                if (atTicks(moveTarget)) {
                    retryAfterRelease = false;
                    if (phase == Phase.RAISING) {
                        phase = Phase.RAISED;
                        wantRaised = true;
                        commandSlide(moveTarget);
                    } else {
                        park();
                        dumpOpen = false;
                        phase = Phase.LOWERED;
                        wantRaised = false;
                    }
                }
            }
        } else if (phase == Phase.RAISED || phase == Phase.CLOSING) {
            if (stallTrip()) {
                failStall();
            } else {
                commandSlide(moveTarget);
            }
        }

        applyGate(phase == Phase.RAISED ? open : closed);
    }

    public void stop() {
        slide.setPower(0);
    }

    public void adjustRaise(double delta) {
        double updated = changeRotations(raiseRotations, delta);
        if (updated == raiseRotations) {
            return;
        }
        raiseRotations = updated;
        save();
    }

    public void adjustLower(double delta) {
        double updated = changeRotations(lowerRotations, delta);
        if (updated == lowerRotations) {
            return;
        }
        lowerRotations = updated;
        save();
    }

    public void adjustSpeed(double delta) {
        if (delta == 0) {
            return;
        }
        double updated = clamp(slideSpeed + delta, 0, 1);
        if (updated == slideSpeed) {
            return;
        }
        slideSpeed = updated;
        save();
    }

    public void adjustClosed(double delta) {
        closed = adjustPosition(closed, delta, KEY_CLOSED);
    }

    public void adjustOpen(double delta) {
        open = adjustPosition(open, delta, KEY_OPEN);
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
        if (phase == Phase.STALLED) {
            return "stalled";
        }
        if (dumpOpen) {
            return "lowered, gate open";
        }
        return "lowered";
    }

    public String formatRaise() {
        return String.format(Locale.US, "%.1f turns", raiseRotations);
    }

    public String formatLower() {
        return String.format(Locale.US, "%.1f turns", lowerRotations);
    }

    public String formatSpeed() {
        return Math.round(slideSpeed * 100) + "%";
    }

    public String formatClosed() {
        return String.format(Locale.US, "%.2f", closed);
    }

    public String formatOpen() {
        return String.format(Locale.US, "%.2f", open);
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_RAISE, (float) raiseRotations)
                .putFloat(KEY_LOWER_TURNS, (float) lowerRotations)
                .putFloat(KEY_SPEED, (float) slideSpeed)
                .putFloat(KEY_CLOSED, (float) closed)
                .putFloat(KEY_OPEN, (float) open)
                .commit();
    }

    private void startRaise() {
        wantRaised = true;
        dumpOpen = false;
        retryAfterRelease = false;
        overActive = false;
        moveTarget = slide.getCurrentPosition() + ticksFor(raiseRotations);
        phase = Phase.RAISING;
        commandSlide(moveTarget);
    }

    private void startLower() {
        wantRaised = false;
        retryAfterRelease = false;
        overActive = false;
        moveTurns = lowerRotations;
        moveTarget = slide.getCurrentPosition();
        phase = Phase.CLOSING;
        closeTimer.reset();
        commandSlide(moveTarget);
    }

    private void failStall() {
        boolean lowering = phase == Phase.LOWERING;
        park();
        awaitingRelease = true;
        retryAfterRelease = true;
        if (lowering) {
            dumpOpen = false;
        }
        phase = lowering ? Phase.LOWERED : Phase.STALLED;
        wantRaised = false;
    }

    private boolean stallTrip() {
        if (!slide.isOverCurrent()) {
            overActive = false;
            return false;
        }
        if (!overActive) {
            overActive = true;
            overTimer.reset();
            return false;
        }
        return overTimer.seconds() >= OVERCURRENT_SECONDS;
    }

    private boolean settled() {
        return phase == Phase.RAISED || phase == Phase.LOWERED;
    }

    private static double changeRotations(double current, double delta) {
        if (delta == 0) {
            return current;
        }
        return clamp(current + delta, 0, MAX_ROTATIONS);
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
        } else if (phase == Phase.LOWERED && dumpOpen) {
            gate.setPosition(open);
        } else {
            gate.setPosition(sequencePosition);
        }
    }

    private void commandSlide(int ticks) {
        slide.setTargetPosition(ticks);
        slide.setPower(slideSpeed);
    }

    private void park() {
        slide.setTargetPosition(slide.getCurrentPosition());
        slide.setPower(0);
    }

    private static int ticksFor(double turns) {
        return (int) Math.round(turns * TICKS_PER_REVOLUTION);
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
        LOWERING,
        STALLED
    }
}
