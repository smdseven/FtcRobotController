package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;

import org.firstinspires.ftc.robotcore.external.navigation.CurrentUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/*
 * Current draw for the motors Flower Teleop commands.
 *
 * Each motor is registered once, after it has been configured. Registration sets
 * an alert at ALERT_AMPS. isOverCurrent() is then true while that channel is at
 * or past the alert. The alert only marks the motor. It does not cut power.
 *
 * update() reads one motor's amps per call and remembers the others, so a full
 * pass of hub current reads does not land in a single drive loop. The overload
 * flags come from the hub bulk data and are read every call.
 */
public class MotorCurrents {

    public static final double ALERT_AMPS = 8.0;

    private final List<Channel> drive = new ArrayList<>();
    private final List<Channel> mechanism = new ArrayList<>();
    private final List<Channel> all = new ArrayList<>();
    private int next = 0;

    public void addDrive(String name, DcMotor motor) {
        add(drive, name, motor);
    }

    public void addMechanism(String name, DcMotor motor) {
        add(mechanism, name, motor);
    }

    public void update() {
        if (all.isEmpty()) {
            return;
        }
        Channel channel = all.get(next);
        next = (next + 1) % all.size();
        channel.amps = channel.motor.getCurrent(CurrentUnit.AMPS);
    }

    public String driveStatus() {
        return format(drive);
    }

    public String mechanismStatus() {
        return format(mechanism);
    }

    /**
     * Names of motors currently past the alert, separated by commas. Empty when
     * none are past it.
     */
    public String overloadStatus() {
        StringBuilder names = new StringBuilder();
        for (Channel channel : all) {
            if (!channel.motor.isOverCurrent()) {
                continue;
            }
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(channel.name);
        }
        return names.toString();
    }

    private void add(List<Channel> group, String name, DcMotor motor) {
        DcMotorEx ex = (DcMotorEx) motor;
        ex.setCurrentAlert(ALERT_AMPS, CurrentUnit.AMPS);
        Channel channel = new Channel(name, ex);
        group.add(channel);
        all.add(channel);
    }

    private static String format(List<Channel> channels) {
        StringBuilder line = new StringBuilder();
        for (Channel channel : channels) {
            if (line.length() > 0) {
                line.append("  ");
            }
            line.append(String.format(Locale.US, "%s %.1fA", channel.name, channel.amps));
            if (channel.motor.isOverCurrent()) {
                line.append(" OVER");
            }
        }
        return line.toString();
    }

    private static final class Channel {
        private final String name;
        private final DcMotorEx motor;
        private double amps;

        private Channel(String name, DcMotorEx motor) {
            this.name = name;
            this.motor = motor;
        }
    }
}
