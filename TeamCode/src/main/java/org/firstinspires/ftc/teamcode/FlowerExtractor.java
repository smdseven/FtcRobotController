package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import java.util.Locale;

/*
 * Servo that pulls pollen out of the bottom of a flower.
 *
 * The Driver Hub configuration names this servo flower_extractor. A match starts
 * off. toggle() switches between the saved off and on positions. The on/off
 * choice is not stored; the two endpoint positions are, and a change is
 * committed immediately.
 *
 * If the servo travels the wrong way, flip SERVO_DIRECTION below.
 */
public class FlowerExtractor {

    public enum State {
        OFF,
        ON
    }

    public static final String SERVO_NAME = "flower_extractor";
    public static final double POSITION_CHANGE_PER_SECOND = 0.20;

    private static final String PREFS_NAME = "flower_extractor";
    private static final String KEY_OFF = "off";
    private static final String KEY_ON = "on";
    private static final double INITIAL_OFF = 0.20;
    private static final double INITIAL_ON = 0.80;
    private static final Servo.Direction SERVO_DIRECTION = Servo.Direction.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private Servo servo = null;
    private double off = INITIAL_OFF;
    private double on = INITIAL_ON;
    private State state = State.OFF;
    private State preview = null;

    public FlowerExtractor(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        off = clamp(preferences.getFloat(KEY_OFF, (float) INITIAL_OFF));
        on = clamp(preferences.getFloat(KEY_ON, (float) INITIAL_ON));
        servo = hardwareMap.get(Servo.class, SERVO_NAME);
        servo.setDirection(SERVO_DIRECTION);
        state = State.OFF;
        apply();
    }

    public void toggle() {
        state = state == State.OFF ? State.ON : State.OFF;
        apply();
    }

    /**
     * While trim is editing one endpoint, the servo moves there. Passing null
     * returns it to the state selected by toggle().
     */
    public void setPreview(State preview) {
        this.preview = preview;
        apply();
    }

    public void adjustOff(double delta) {
        off = adjust(off, delta, KEY_OFF);
    }

    public void adjustOn(double delta) {
        on = adjust(on, delta, KEY_ON);
    }

    public State getState() {
        return state;
    }

    public String formatOff() {
        return format(off);
    }

    public String formatOn() {
        return format(on);
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_OFF, (float) off)
                .putFloat(KEY_ON, (float) on)
                .commit();
    }

    private void apply() {
        State shown = preview == null ? state : preview;
        servo.setPosition(shown == State.OFF ? off : on);
    }

    private double adjust(double current, double delta, String key) {
        if (delta == 0) {
            return current;
        }
        double updated = clamp(current + delta);
        if (updated == current) {
            return current;
        }
        preferences.edit().putFloat(key, (float) updated).commit();
        apply();
        return updated;
    }

    private static String format(double position) {
        return String.format(Locale.US, "%.2f", position);
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
