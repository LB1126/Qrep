package auto;

import com.pedropathing.algorithm.Foresight;
import com.pedropathing.algorithm.ForesightConfig;
import com.pedropathing.controllers.Controller;
import com.pedropathing.follower.Follower;
import com.pedropathing.math.Matrix;
import com.pedropathing.math.Vector2D;
import com.pedropathing.revhub.drivetrains.Mecanum;
import com.pedropathing.revhub.drivetrains.MecanumConfig;
import com.pedropathing.revhub.localizers.Encoder;
import com.pedropathing.revhub.localizers.RevHubIMU;
import com.pedropathing.revhub.localizers.TwoWheelConfig;
import com.pedropathing.revhub.localizers.TwoWheelLocalizer;
import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;

/** Settings for Pedro Pathing. The ones marked PLACEHOLDER are guesses, until the odometry is installed and tuned. */
public class PedroConstants {

    /**
     * KEEP THIS FALSE until both odometry wheels are installed and every PLACEHOLDER is replaced.
     * Without them, Pedro thinks the robot isn't moving, so it would keep driving until it hits something.
     */
    public static final boolean ODOMETRY_READY = false;

    /** Same names and directions as in Drive. */
    public static final MecanumConfig DRIVE = new MecanumConfig(c -> {
        c.frontLeftName.set("front_left");
        c.frontRightName.set("front_right");
        c.backLeftName.set("back_left");
        c.backRightName.set("back_right");
        c.frontLeftDirection.set(DcMotorSimple.Direction.FORWARD);
        c.frontRightDirection.set(DcMotorSimple.Direction.REVERSE);
        c.backLeftDirection.set(DcMotorSimple.Direction.FORWARD);
        c.backRightDirection.set(DcMotorSimple.Direction.REVERSE);
    });

    /** PLACEHOLDER, all of it. The Quickstart's Two Wheel Tuner gives the real numbers. */
    public static final TwoWheelConfig ODOMETRY = new TwoWheelConfig(c -> {
        c.xPodName.set("front_left");  // The motor whose encoder port the forward wheel is plugged into.
        c.yPodName.set("front_right"); // The same for the sideways wheel.
        c.imuName.set("imu");
        c.forwardTicksToInches.set(0.002);
        c.strafeTicksToInches.set(0.002);
        c.xPodOffset.set(0.0);
        c.yPodOffset.set(0.0);
        c.xPodDirection.set(Encoder.FORWARD);
        c.yPodDirection.set(Encoder.FORWARD);
        c.imu.set(new RevHubIMU(new RevHubOrientationOnRobot( // How the Control Hub is mounted.
                RevHubOrientationOnRobot.LogoFacingDirection.UP,
                RevHubOrientationOnRobot.UsbFacingDirection.FORWARD)));
    });

    /** PLACEHOLDER, all of it. The Quickstart's Foresight Tuner gives the real numbers. */
    public static final ForesightConfig FOLLOWING = new ForesightConfig(c -> {
        c.maxPathSpeed.set(0.4); // Part of full speed. Slow on purpose. Raise it once the paths work.

        c.maxAchievableForwardVelocity.set(55.0); // Inches per second.
        c.maxAchievableStrafeVelocity.set(45.0);
        c.naturalForwardDeceleration.set(45.0);   // Inches per second, per second.
        c.naturalStrafeDeceleration.set(70.0);
        c.linearBrakeCoefficients.set(Matrix.diag(0.08, 0.07));
        c.quadraticBrakeCoefficients.set(Matrix.diag(0.0015, 0.0015));
        c.headingBrakeCoefficients.set(Vector2D.cartesian(0.06, 0.005));

        c.forwardTranslational.set(Controller.proportional(0.08));
        c.strafeTranslational.set(Controller.proportional(0.1));
        c.headingFeedback.set(Controller.proportional(1.2));
        c.coast.set(Controller.proportionalFeedforward(0.018));
        c.brake.set(Controller.proportionalFeedforward(0.018));
    });

    public static Follower createFollower(HardwareMap hardwareMap) {
        return new Follower(new TwoWheelLocalizer(hardwareMap, ODOMETRY), new Mecanum(hardwareMap, DRIVE), new Foresight(FOLLOWING));
    }
}
