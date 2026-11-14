package org.firstinspires.ftc.teamcode;

import android.graphics.Color;
import android.util.Size;

import com.qualcomm.hardware.dfrobot.HuskyLens;
import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.hardware.AnalogInput;
import com.qualcomm.robotcore.hardware.ColorSensor;
import com.qualcomm.robotcore.hardware.DigitalChannel;
import com.qualcomm.robotcore.hardware.DistanceSensor;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.NormalizedColorSensor;
import com.qualcomm.robotcore.hardware.NormalizedRGBA;
import com.qualcomm.robotcore.hardware.OpticalDistanceSensor;
import com.qualcomm.robotcore.hardware.SwitchableLight;
import com.qualcomm.robotcore.hardware.TouchSensor;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.firstinspires.ftc.robotcore.external.navigation.UnnormalizedAngleUnit;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.apriltag.AprilTagClusterDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagDetection;
import org.firstinspires.ftc.vision.apriltag.AprilTagGameDatabase;
import org.firstinspires.ftc.vision.apriltag.AprilTagPoseFtc;
import org.firstinspires.ftc.vision.apriltag.AprilTagProcessor;
import org.firstinspires.ftc.vision.apriltag.AprilTagSingleDetection;
import org.opencv.core.Point;

import java.util.List;
import java.util.Locale;

/*
 * Optional sensors for Experimental Teleop. A device that is missing or fails to start
 * is reported on its page and does not stop the rest of the robot.
 *
 * Driver Hub configuration names: pinpoint, huskylens, webcam, color_sensor,
 * touch_sensor, limit_switch, ranger.
 */
class ExperimentalSensors {

    private static final int MAX_DETECTIONS = 4;
    private static final float COLOR_GAIN = 2;
    // SWYFT's published linear fit for the Ranger's default 20 degree mode.
    // inches = voltage * SLOPE + INTERCEPT, from their testing spreadsheet.
    private static final double RANGER_INCHES_PER_VOLT = 48.78136376;
    private static final double RANGER_INCH_INTERCEPT = -4.985354503;

    private static final HuskyLens.Algorithm[] ALGORITHMS = {
            HuskyLens.Algorithm.FACE_RECOGNITION,
            HuskyLens.Algorithm.OBJECT_TRACKING,
            HuskyLens.Algorithm.OBJECT_RECOGNITION,
            HuskyLens.Algorithm.OBJECT_CLASSIFICATION,
            HuskyLens.Algorithm.COLOR_RECOGNITION,
            HuskyLens.Algorithm.LINE_TRACKING,
            HuskyLens.Algorithm.TAG_RECOGNITION
    };

    private GoBildaPinpointDriver pinpoint;
    private String pinpointFault;
    private HuskyLens huskyLens;
    private boolean huskyReady;
    private int algorithmIndex = indexOf(HuskyLens.Algorithm.TAG_RECOGNITION);
    private VisionPortal visionPortal;
    private AprilTagProcessor aprilTag;
    private NormalizedColorSensor colorSensor;
    private TouchSensor touchSensor;
    private DigitalChannel limitSwitch;
    private AnalogInput ranger;

    void start(HardwareMap hardwareMap) {
        pinpoint = optional(hardwareMap, GoBildaPinpointDriver.class, "pinpoint");
        if (pinpoint != null) {
            try {
                // Offsets stay at zero until this robot's pod positions are measured.
                // X increases forward and Y increases left only if the pod directions match.
                pinpoint.setOffsets(0, 0, DistanceUnit.MM);
                pinpoint.setEncoderResolution(GoBildaPinpointDriver.GoBildaOdometryPods.goBILDA_4_BAR_POD);
                pinpoint.setEncoderDirections(
                        GoBildaPinpointDriver.EncoderDirection.FORWARD,
                        GoBildaPinpointDriver.EncoderDirection.FORWARD);
                pinpoint.resetPosAndIMU();
            } catch (RuntimeException e) {
                pinpointFault = e.getClass().getSimpleName();
                pinpoint = null;
            }
        }

        huskyLens = optional(hardwareMap, HuskyLens.class, "huskylens");
        if (huskyLens != null) {
            try {
                huskyReady = huskyLens.knock();
                if (huskyReady) {
                    huskyLens.selectAlgorithm(ALGORITHMS[algorithmIndex]);
                }
            } catch (RuntimeException e) {
                huskyReady = false;
            }
        }

        WebcamName webcam = optional(hardwareMap, WebcamName.class, "webcam");
        if (webcam != null) {
            try {
                aprilTag = new AprilTagProcessor.Builder()
                        .setTagLibrary(AprilTagGameDatabase.getCurrentGameTagLibrary())
                        .setOutputUnits(DistanceUnit.INCH, AngleUnit.DEGREES)
                        .build();
                aprilTag.setDecimation(3);
                visionPortal = new VisionPortal.Builder()
                        .setCamera(webcam)
                        .setCameraResolution(new Size(640, 480))
                        .setStreamFormat(VisionPortal.StreamFormat.MJPEG)
                        .enableLiveView(true)
                        .addProcessor(aprilTag)
                        .build();
            } catch (RuntimeException e) {
                aprilTag = null;
                if (visionPortal != null) {
                    visionPortal.close();
                    visionPortal = null;
                }
            }
        }

        colorSensor = optional(hardwareMap, NormalizedColorSensor.class, "color_sensor");
        if (colorSensor != null) {
            try {
                if (colorSensor instanceof SwitchableLight) {
                    ((SwitchableLight) colorSensor).enableLight(true);
                }
                colorSensor.setGain(COLOR_GAIN);
            } catch (RuntimeException e) {
                colorSensor = null;
            }
        }

        touchSensor = optional(hardwareMap, TouchSensor.class, "touch_sensor");
        limitSwitch = optional(hardwareMap, DigitalChannel.class, "limit_switch");
        if (limitSwitch != null) {
            try {
                limitSwitch.setMode(DigitalChannel.Mode.INPUT);
            } catch (RuntimeException e) {
                limitSwitch = null;
            }
        }
        ranger = optional(hardwareMap, AnalogInput.class, "ranger");
    }

    void update() {
        if (pinpoint == null) {
            return;
        }
        try {
            pinpoint.update();
            pinpointFault = null;
        } catch (RuntimeException e) {
            pinpointFault = e.getClass().getSimpleName();
        }
    }

    void cycleAlgorithm(int direction) {
        if (huskyLens == null || !huskyReady) {
            return;
        }
        int count = ALGORITHMS.length;
        algorithmIndex = Math.floorMod(algorithmIndex + direction, count);
        try {
            huskyLens.selectAlgorithm(ALGORITHMS[algorithmIndex]);
        } catch (RuntimeException e) {
            huskyReady = false;
        }
    }

    void resetPinpoint() {
        if (pinpoint == null) {
            return;
        }
        try {
            pinpoint.resetPosAndIMU();
            pinpointFault = null;
        } catch (RuntimeException e) {
            pinpointFault = e.getClass().getSimpleName();
        }
    }

    void close() {
        if (visionPortal != null) {
            visionPortal.close();
            visionPortal = null;
        }
    }

    String foundSummary() {
        return "pinpoint " + presence(pinpoint)
                + ", webcam " + presence(visionPortal)
                + ", huskylens " + presence(huskyLens)
                + ", color " + presence(colorSensor)
                + ", touch " + presence(touchSensor)
                + ", limit " + presence(limitSwitch)
                + ", ranger " + presence(ranger);
    }

    void addTelemetry(Telemetry telemetry, SensorPage page) {
        if (page == SensorPage.PINPOINT) {
            addPinpoint(telemetry);
        } else if (page == SensorPage.APRIL_TAG) {
            addAprilTag(telemetry);
        } else if (page == SensorPage.HUSKY_LENS) {
            addHuskyLens(telemetry);
        } else if (page == SensorPage.COLOR) {
            addColor(telemetry);
        } else if (page == SensorPage.SWITCHES) {
            addSwitches(telemetry);
        }
    }

    private void addPinpoint(Telemetry telemetry) {
        telemetry.addLine("Cross resets pose and IMU. Hold the robot still.");
        telemetry.addLine("X count should rise when pushed forward. Y count should rise when pushed left.");
        if (pinpoint == null) {
            telemetry.addData("Pinpoint", pinpointFault == null ? "not configured" : pinpointFault);
            return;
        }
        if (pinpointFault != null) {
            telemetry.addData("Pinpoint", pinpointFault);
            return;
        }
        try {
            telemetry.addData("Status", words(pinpoint.getDeviceStatus().name()));
            telemetry.addData("Frequency", "%.0f Hz", pinpoint.getFrequency());
            telemetry.addData("Loop", "%d us", pinpoint.getLoopTime());
            telemetry.addData("X / Y", "%.2f in, %.2f in",
                    pinpoint.getPosX(DistanceUnit.INCH),
                    pinpoint.getPosY(DistanceUnit.INCH));
            telemetry.addData("Heading", "%.1f deg", pinpoint.getHeading(AngleUnit.DEGREES));
            telemetry.addData("Velocity", "%.2f in/s, %.2f in/s, %.1f deg/s",
                    pinpoint.getVelX(DistanceUnit.INCH),
                    pinpoint.getVelY(DistanceUnit.INCH),
                    pinpoint.getHeadingVelocity(UnnormalizedAngleUnit.DEGREES));
            telemetry.addData("Encoder X / Y", "%d, %d", pinpoint.getEncoderX(), pinpoint.getEncoderY());
            telemetry.addData("Offsets", "0 mm, 0 mm");
        } catch (RuntimeException e) {
            telemetry.addData("Pinpoint", e.getClass().getSimpleName());
        }
    }

    private void addAprilTag(Telemetry telemetry) {
        telemetry.addLine("Pose is relative to the camera, not the field.");
        if (visionPortal == null || aprilTag == null) {
            telemetry.addData("Webcam", "not configured");
            return;
        }
        List<AprilTagDetection> detections;
        try {
            telemetry.addData("Camera", words(visionPortal.getCameraState().name()));
            telemetry.addData("FPS", "%.1f", visionPortal.getFps());
            detections = aprilTag.getDetections();
        } catch (RuntimeException e) {
            telemetry.addData("Webcam", e.getClass().getSimpleName());
            return;
        }
        telemetry.addData("Detections", detections.size());
        int shown = 0;
        for (AprilTagDetection detection : detections) {
            if (shown >= MAX_DETECTIONS) {
                break;
            }
            shown++;
            String label = Integer.toString(shown);
            if (detection instanceof AprilTagSingleDetection) {
                addSingleTag(telemetry, label, (AprilTagSingleDetection) detection);
            } else if (detection instanceof AprilTagClusterDetection) {
                addCluster(telemetry, label, (AprilTagClusterDetection) detection);
            }
        }
        if (detections.size() > shown) {
            telemetry.addData("More", "%d not shown", detections.size() - shown);
        }
    }

    private void addSingleTag(Telemetry telemetry, String label, AprilTagSingleDetection detection) {
        String name = detection.metadata == null ? "unknown" : detection.metadata.name;
        telemetry.addData("Tag " + label, "id %d  %s", detection.id, name);
        telemetry.addData("Tag " + label + " quality", "hamming %d  margin %.1f",
                detection.hamming, detection.decisionMargin);
        if (detection.center != null) {
            telemetry.addData("Tag " + label + " center", "%.0f, %.0f px",
                    detection.center.x, detection.center.y);
        }
        telemetry.addData("Tag " + label + " corners", corners(detection.corners));
        addPose(telemetry, "Tag " + label, detection.ftcPose);
    }

    private void addCluster(Telemetry telemetry, String label, AprilTagClusterDetection detection) {
        String name = detection.metadata == null ? "unknown" : detection.metadata.name;
        telemetry.addData("Cluster " + label, "%s  %d%%", name, detection.percentClusterFound);
        addPose(telemetry, "Cluster " + label, detection.ftcPose);
    }

    private void addPose(Telemetry telemetry, String label, AprilTagPoseFtc pose) {
        if (pose == null) {
            telemetry.addData(label + " pose", "unavailable");
            return;
        }
        telemetry.addData(label + " XYZ", "%.1f, %.1f, %.1f in", pose.x, pose.y, pose.z);
        telemetry.addData(label + " pitch roll yaw", "%.1f, %.1f, %.1f deg",
                pose.pitch, pose.roll, pose.yaw);
        telemetry.addData(label + " range bearing elevation", "%.1f in, %.1f deg, %.1f deg",
                pose.range, pose.bearing, pose.elevation);
    }

    private void addHuskyLens(Telemetry telemetry) {
        telemetry.addLine("D-pad left/right changes the algorithm. Boxes are pixels, not a 3D pose.");
        if (huskyLens == null) {
            telemetry.addData("HuskyLens", "not configured");
            return;
        }
        if (!huskyReady) {
            telemetry.addData("HuskyLens", "not communicating");
            return;
        }
        HuskyLens.Algorithm algorithm = ALGORITHMS[algorithmIndex];
        telemetry.addData("Algorithm", words(algorithm.name()));
        try {
            if (algorithm == HuskyLens.Algorithm.LINE_TRACKING) {
                HuskyLens.Arrow[] arrows = huskyLens.arrows();
                int count = arrows == null ? 0 : arrows.length;
                telemetry.addData("Arrows", count);
                int shown = Math.min(count, MAX_DETECTIONS);
                for (int i = 0; i < shown; i++) {
                    HuskyLens.Arrow arrow = arrows[i];
                    telemetry.addData("Arrow " + (i + 1),
                            "id %d  %d,%d -> %d,%d",
                            arrow.id, arrow.x_origin, arrow.y_origin, arrow.x_target, arrow.y_target);
                }
            } else {
                HuskyLens.Block[] blocks = huskyLens.blocks();
                int count = blocks == null ? 0 : blocks.length;
                telemetry.addData("Blocks", count);
                int shown = Math.min(count, MAX_DETECTIONS);
                for (int i = 0; i < shown; i++) {
                    HuskyLens.Block block = blocks[i];
                    telemetry.addData("Block " + (i + 1), "id %d  center %d,%d", block.id, block.x, block.y);
                    telemetry.addData("Block " + (i + 1) + " size", "%d x %d  left %d  top %d",
                            block.width, block.height, block.left, block.top);
                }
            }
        } catch (RuntimeException e) {
            telemetry.addData("HuskyLens", e.getClass().getSimpleName());
        }
    }

    private void addColor(Telemetry telemetry) {
        if (colorSensor == null) {
            telemetry.addData("Color", "not configured");
            return;
        }
        try {
            telemetry.addData("Gain", "%.2f", colorSensor.getGain());
            NormalizedRGBA color = colorSensor.getNormalizedColors();
            telemetry.addData("Normalized RGBA", "%.3f, %.3f, %.3f, %.3f",
                    color.red, color.green, color.blue, color.alpha);
            float[] hsv = new float[3];
            Color.colorToHSV(color.toColor(), hsv);
            telemetry.addData("HSV", "%.0f, %.3f, %.3f", hsv[0], hsv[1], hsv[2]);
            if (colorSensor instanceof ColorSensor) {
                ColorSensor raw = (ColorSensor) colorSensor;
                telemetry.addData("Raw RGBA", "%d, %d, %d, %d", raw.red(), raw.green(), raw.blue(), raw.alpha());
            }
            if (colorSensor instanceof OpticalDistanceSensor) {
                telemetry.addData("Light", "%.3f", ((OpticalDistanceSensor) colorSensor).getLightDetected());
            }
            if (colorSensor instanceof DistanceSensor) {
                telemetry.addData("Proximity", "%.2f in",
                        ((DistanceSensor) colorSensor).getDistance(DistanceUnit.INCH));
            }
        } catch (RuntimeException e) {
            telemetry.addData("Color", e.getClass().getSimpleName());
        }
    }

    private void addSwitches(Telemetry telemetry) {
        if (touchSensor == null) {
            telemetry.addData("Touch", "not configured");
        } else {
            try {
                telemetry.addData("Touch", touchSensor.isPressed() ? "pressed" : "not pressed");
            } catch (RuntimeException e) {
                telemetry.addData("Touch", e.getClass().getSimpleName());
            }
        }
        if (limitSwitch == null) {
            telemetry.addData("Limit", "not configured");
        } else {
            try {
                boolean rawHigh = limitSwitch.getState();
                telemetry.addData("Limit raw", rawHigh ? "high" : "low");
                telemetry.addData("Limit", rawHigh ? "not pressed" : "pressed");
            } catch (RuntimeException e) {
                telemetry.addData("Limit", e.getClass().getSimpleName());
            }
        }
        if (ranger == null) {
            telemetry.addData("Ranger", "not configured");
            return;
        }
        try {
            double voltage = ranger.getVoltage();
            double inches = voltage * RANGER_INCHES_PER_VOLT + RANGER_INCH_INTERCEPT;
            telemetry.addData("Ranger voltage", "%.3f V  max %.2f V", voltage, ranger.getMaxVoltage());
            telemetry.addData("Ranger 20 deg", "%.1f in", inches);
        } catch (RuntimeException e) {
            telemetry.addData("Ranger", e.getClass().getSimpleName());
        }
    }

    private static String corners(Point[] corners) {
        if (corners == null || corners.length == 0) {
            return "none";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < corners.length; i++) {
            if (i > 0) {
                builder.append("  ");
            }
            builder.append(String.format(Locale.US, "%.0f,%.0f", corners[i].x, corners[i].y));
        }
        return builder.toString();
    }

    private static String presence(Object device) {
        return device == null ? "missing" : "ok";
    }

    private static String words(String enumName) {
        return enumName.replace('_', ' ').toLowerCase(Locale.US);
    }

    private static int indexOf(HuskyLens.Algorithm algorithm) {
        for (int i = 0; i < ALGORITHMS.length; i++) {
            if (ALGORITHMS[i] == algorithm) {
                return i;
            }
        }
        return 0;
    }

    private static <T> T optional(HardwareMap hardwareMap, Class<T> type, String name) {
        try {
            return hardwareMap.tryGet(type, name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    enum SensorPage {
        MATCH("Match"),
        PINPOINT("Pinpoint"),
        APRIL_TAG("AprilTag"),
        HUSKY_LENS("HuskyLens"),
        COLOR("Color"),
        SWITCHES("Switches");

        private final String label;

        SensorPage(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        static SensorPage adjacent(SensorPage page, int direction) {
            SensorPage[] pages = values();
            int index = page.ordinal() + direction;
            if (index < 0) {
                index = pages.length - 1;
            } else if (index >= pages.length) {
                index = 0;
            }
            return pages[index];
        }
    }
}
