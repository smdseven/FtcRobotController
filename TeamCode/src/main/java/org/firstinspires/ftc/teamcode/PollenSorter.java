package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import java.util.Locale;

/*
 * Servo that sends intake pollen either into the shooter magazine or into the
 * apparatus at the top of the viper slide.
 *
 * The Driver Hub configuration names this servo pollen_sorter. A match starts
 * on the magazine position. toggle() switches between the two saved positions.
 * The chosen side is not stored; the two endpoint positions are, and a change
 * is committed immediately.
 *
 * If the servo travels the wrong way, flip SERVO_DIRECTION below.
 */
public class PollenSorter {

    public enum Side {
        MAGAZINE,
        BASKET
    }

    public static final String SERVO_NAME = "pollen_sorter";
    public static final double POSITION_CHANGE_PER_SECOND = 0.20;

    private static final String PREFS_NAME = "pollen_sorter";
    private static final String KEY_MAGAZINE = "magazine";
    private static final String KEY_BASKET = "basket";
    private static final double INITIAL_MAGAZINE = 0.20;
    private static final double INITIAL_BASKET = 0.80;
    private static final Servo.Direction SERVO_DIRECTION = Servo.Direction.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private Servo servo = null;
    private double magazine = INITIAL_MAGAZINE;
    private double basket = INITIAL_BASKET;
    private Side side = Side.MAGAZINE;
    private Side preview = null;

    public PollenSorter(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        magazine = clamp(preferences.getFloat(KEY_MAGAZINE, (float) INITIAL_MAGAZINE));
        basket = clamp(preferences.getFloat(KEY_BASKET, (float) INITIAL_BASKET));
        servo = hardwareMap.get(Servo.class, SERVO_NAME);
        servo.setDirection(SERVO_DIRECTION);
        side = Side.MAGAZINE;
        apply();
    }

    public void toggle() {
        side = side == Side.MAGAZINE ? Side.BASKET : Side.MAGAZINE;
        apply();
    }

    /**
     * While trim is editing one endpoint, the servo moves there. Passing null
     * returns it to the side selected by toggle().
     */
    public void setPreview(Side preview) {
        this.preview = preview;
        apply();
    }

    public void adjustMagazine(double delta) {
        magazine = adjust(magazine, delta, KEY_MAGAZINE);
    }

    public void adjustBasket(double delta) {
        basket = adjust(basket, delta, KEY_BASKET);
    }

    public Side getSide() {
        return side;
    }

    public String formatMagazine() {
        return format(magazine);
    }

    public String formatBasket() {
        return format(basket);
    }

    public void save() {
        preferences.edit()
                .putFloat(KEY_MAGAZINE, (float) magazine)
                .putFloat(KEY_BASKET, (float) basket)
                .commit();
    }

    private void apply() {
        Side shown = preview == null ? side : preview;
        servo.setPosition(shown == Side.MAGAZINE ? magazine : basket);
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
