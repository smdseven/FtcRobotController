package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.robotcore.hardware.HardwareMap;

import java.util.Locale;

/*
 * Stops Flower Teleop after a saved match time.
 *
 * The limit starts on, at 2:00, so a competition run shuts the robot down even
 * if nobody opens trim. Turn it off for practice. The time stays from 30 seconds
 * to 3 minutes. Elapsed time starts when the driver presses Play.
 */
public class MatchLimit {

    public static final double SECONDS_CHANGE_PER_SECOND = 30;
    public static final double INITIAL_SECONDS = 120;

    private static final String PREFS_NAME = "match_limit";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_SECONDS = "seconds";
    private static final double MIN_SECONDS = 30;
    private static final double MAX_SECONDS = 180;

    private final SharedPreferences preferences;
    private boolean enabled = true;
    private double seconds = INITIAL_SECONDS;

    public MatchLimit(HardwareMap hardwareMap) {
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        enabled = preferences.getBoolean(KEY_ENABLED, true);
        seconds = clamp(preferences.getFloat(KEY_SECONDS, (float) INITIAL_SECONDS));
    }

    public boolean expired(double elapsedSeconds) {
        return enabled && elapsedSeconds >= seconds;
    }

    public void setEnabled(boolean enabled) {
        if (enabled == this.enabled) {
            return;
        }
        this.enabled = enabled;
        save();
    }

    public void adjustSeconds(double delta) {
        if (delta == 0) {
            return;
        }
        double updated = clamp(seconds + delta);
        if (updated == seconds) {
            return;
        }
        seconds = updated;
        save();
    }

    public String formatEnabled() {
        return enabled ? "on" : "off";
    }

    public String formatSeconds() {
        return clock(seconds);
    }

    public String status(double elapsedSeconds) {
        if (!enabled) {
            return "off";
        }
        if (elapsedSeconds >= seconds) {
            return "stopped";
        }
        return clock(Math.max(0, seconds - elapsedSeconds));
    }

    public void save() {
        preferences.edit()
                .putBoolean(KEY_ENABLED, enabled)
                .putFloat(KEY_SECONDS, (float) seconds)
                .commit();
    }

    private static String clock(double totalSeconds) {
        int rounded = (int) Math.round(totalSeconds);
        return String.format(Locale.US, "%d:%02d", rounded / 60, rounded % 60);
    }

    private static double clamp(double value) {
        return Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, value));
    }
}
