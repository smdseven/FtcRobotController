package org.firstinspires.ftc.teamcode;

import android.content.Context;
import android.content.SharedPreferences;

import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.AngularVelocity;

import java.util.Locale;

/*
 * Holds the robot's heading while the driver holds the anchor button.
 *
 * The Control Hub IMU reports yaw and yaw rate. It does not report forward or
 * sideways motion, so hold() commands no translation. The wheels stay in brake
 * and only resist a shove passively. Yaw power cancels heading drift.
 *
 * IMU yaw is positive counterclockwise. Mecanum yaw is positive clockwise, so
 * clockwise power is YAW_GAIN_PER_DEGREE times how far the yaw has moved
 * counterclockwise from the snapshot, plus YAW_RATE_GAIN_PER_DEGREE_PER_SECOND
 * times the counterclockwise yaw rate. An error inside DEADBAND_DEGREES adds
 * no proportional power, which keeps the wheels from hunting around the
 * snapshot. The rate term still resists a spin.
 *
 * The REV logo facing and the USB-port facing are saved on the Control Hub.
 * They start as logo up and USB forward. A pair on the same axis is skipped,
 * because that mounting is impossible. Changing either facing re-initializes
 * the IMU and drops the yaw snapshot. The next hold() takes a new one.
 *
 * The IMU has to be in the active Driver Hub configuration. Scan does not add
 * it. init() looks for the name "imu", then for any other configured IMU. If
 * neither is present, the anchor stays off and the rest of teleop still runs.
 */
public class HeadingAnchor {

    public static final String IMU_NAME = "imu";
    public static final double YAW_GAIN_PER_DEGREE = 0.03;
    public static final double YAW_RATE_GAIN_PER_DEGREE_PER_SECOND = 0.005;
    public static final double DEADBAND_DEGREES = 1.0;

    private static final String PREFS_NAME = "heading_anchor";
    private static final String KEY_LOGO = "logo";
    private static final String KEY_USB = "usb";
    private static final RevHubOrientationOnRobot.LogoFacingDirection DEFAULT_LOGO =
            RevHubOrientationOnRobot.LogoFacingDirection.UP;
    private static final RevHubOrientationOnRobot.UsbFacingDirection DEFAULT_USB =
            RevHubOrientationOnRobot.UsbFacingDirection.FORWARD;

    private final HardwareMap hardwareMap;
    private final SharedPreferences preferences;
    private IMU imu = null;
    private RevHubOrientationOnRobot.LogoFacingDirection logo = DEFAULT_LOGO;
    private RevHubOrientationOnRobot.UsbFacingDirection usb = DEFAULT_USB;
    private boolean holding = false;
    private double targetYaw = 0;
    private double lastError = 0;

    public HeadingAnchor(HardwareMap hardwareMap) {
        this.hardwareMap = hardwareMap;
        preferences = hardwareMap.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void init() {
        logo = readFacing(preferences.getString(KEY_LOGO, null), DEFAULT_LOGO);
        usb = readFacing(preferences.getString(KEY_USB, null), DEFAULT_USB);
        if (sameAxis(logo, usb)) {
            logo = DEFAULT_LOGO;
            usb = DEFAULT_USB;
        }
        imu = hardwareMap.tryGet(IMU.class, IMU_NAME);
        if (imu == null) {
            for (IMU candidate : hardwareMap.getAll(IMU.class)) {
                imu = candidate;
                break;
            }
        }
        if (imu != null) {
            applyOrientation();
        }
    }

    public boolean available() {
        return imu != null;
    }

    /**
     * Snapshot yaw on the first call of a hold, then twist the drive to cancel
     * heading error. Translation power stays at zero. Does nothing when no IMU
     * is configured.
     */
    public void hold(MecanumDrive drive) {
        if (imu == null) {
            return;
        }
        if (!holding) {
            targetYaw = yawDegrees();
            holding = true;
        }
        lastError = AngleUnit.normalizeDegrees(yawDegrees() - targetYaw);
        drive.driveUnscaled(0, 0, yawPowerToward(targetYaw));
    }

    /**
     * Clockwise power that twists toward targetYaw. The sweep uses this with
     * {@link #yawDegrees()} so both features share the IMU initialized here.
     * Returns 0 when no IMU is configured.
     */
    public double yawPowerToward(double targetYaw) {
        if (imu == null) {
            return 0;
        }
        double error = AngleUnit.normalizeDegrees(yawDegrees() - targetYaw);
        double yaw = YAW_RATE_GAIN_PER_DEGREE_PER_SECOND * yawRateDegreesPerSecond();
        if (Math.abs(error) >= DEADBAND_DEGREES) {
            yaw += YAW_GAIN_PER_DEGREE * error;
        }
        return clamp(yaw, -1, 1);
    }

    public double yawDegrees() {
        if (imu == null) {
            return 0;
        }
        return imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES);
    }

    public double yawRateDegreesPerSecond() {
        if (imu == null) {
            return 0;
        }
        AngularVelocity velocity = imu.getRobotAngularVelocity(AngleUnit.DEGREES);
        return velocity.zRotationRate;
    }

    public void release() {
        holding = false;
    }

    public void stepLogo(int direction) {
        if (direction == 0) {
            return;
        }
        RevHubOrientationOnRobot.LogoFacingDirection[] facings =
                RevHubOrientationOnRobot.LogoFacingDirection.values();
        RevHubOrientationOnRobot.LogoFacingDirection next = logo;
        for (int i = 0; i < facings.length; i++) {
            next = facings[wrap(next.ordinal() + direction, facings.length)];
            if (!sameAxis(next, usb)) {
                break;
            }
        }
        if (next == logo) {
            return;
        }
        logo = next;
        save();
        applyOrientation();
    }

    public void stepUsb(int direction) {
        if (direction == 0) {
            return;
        }
        RevHubOrientationOnRobot.UsbFacingDirection[] facings =
                RevHubOrientationOnRobot.UsbFacingDirection.values();
        RevHubOrientationOnRobot.UsbFacingDirection next = usb;
        for (int i = 0; i < facings.length; i++) {
            next = facings[wrap(next.ordinal() + direction, facings.length)];
            if (!sameAxis(logo, next)) {
                break;
            }
        }
        if (next == usb) {
            return;
        }
        usb = next;
        save();
        applyOrientation();
    }

    public String status() {
        if (imu == null) {
            return "not configured";
        }
        if (!holding) {
            return "off";
        }
        return String.format(Locale.US, "holding %+.0f deg", lastError);
    }

    public String formatLogo() {
        return logo.name().toLowerCase(Locale.US);
    }

    public String formatUsb() {
        return usb.name().toLowerCase(Locale.US);
    }

    public void save() {
        preferences.edit()
                .putString(KEY_LOGO, logo.name())
                .putString(KEY_USB, usb.name())
                .commit();
    }

    private void applyOrientation() {
        if (imu == null) {
            holding = false;
            return;
        }
        IMU.Parameters parameters = new IMU.Parameters(new RevHubOrientationOnRobot(logo, usb));
        if (!imu.initialize(parameters)) {
            throw new RuntimeException("Control Hub IMU did not initialize");
        }
        holding = false;
    }

    private static boolean sameAxis(
            RevHubOrientationOnRobot.LogoFacingDirection logoFacing,
            RevHubOrientationOnRobot.UsbFacingDirection usbFacing) {
        return axis(logoFacing.name()) == axis(usbFacing.name());
    }

    private static int axis(String facing) {
        if ("UP".equals(facing) || "DOWN".equals(facing)) {
            return 0;
        }
        if ("FORWARD".equals(facing) || "BACKWARD".equals(facing)) {
            return 1;
        }
        return 2;
    }

    private static int wrap(int index, int length) {
        if (index < 0) {
            return length - 1;
        }
        if (index >= length) {
            return 0;
        }
        return index;
    }

    private static <T extends Enum<T>> T readFacing(String saved, T fallback) {
        if (saved == null) {
            return fallback;
        }
        for (T value : fallback.getDeclaringClass().getEnumConstants()) {
            if (value.name().equals(saved)) {
                return value;
            }
        }
        return fallback;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
