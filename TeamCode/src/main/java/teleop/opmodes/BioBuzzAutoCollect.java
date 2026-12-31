package teleop.opmodes;

import static robotparts.RobotConfig.drive;
import static robotparts.RobotConfig.intake;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.hardware.Gamepad;

import org.firstinspires.ftc.vision.VisionPortal.StreamFormat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import global.Common;
import teleop.Tele;
import vision.Ball;
import vision.BallCamera;
import vision.BallChaser;
import vision.PollenTracker;

/**
 * THE ROBOT DRIVES BY ITSELF. It looks for balls with the front camera, drives to them and takes them in.
 * It can't see walls, people or other robots, so clear the floor and keep a finger on Stop.
 *
 * During Init, choose what to collect on gamepad 1: A = only pollen, X = pollen and blue nectar, B = pollen and red nectar.
 * It stops for good at MAX_BALLS, after MAX_SEC, if it finds nothing, or if the camera stops.
 * Touching any stick, trigger or button on either gamepad after Play also stops it.
 */
@Autonomous(name = "BioBuzz Auto Collect", group = "Qbit")
public class BioBuzzAutoCollect extends Tele {

    private static final int MAX_BALLS = 4; // The most a robot may have (G407).
    private static final double MAX_SEC = 30;

    private BallCamera camera;
    private final EnumSet<Ball.Type> wanted = EnumSet.of(Ball.Type.POLLEN);
    private final List<PollenTracker> trackers = new ArrayList<>(); // One for each type we want.
    private BallChaser chaser;
    private BallChaser.State lastState;

    @Override
    public void initTele() {
        camera = new BallCamera();
        camera.checkAll = true;
        camera.start(Common.QhardwareMap.get(), "Webcam 1", StreamFormat.MJPEG);
    }

    @Override
    public void init_loop() {
        Gamepad pad = Common.gamepad1.get();
        if (pad.a) choose(null);
        else if (pad.x) choose(Ball.Type.BLUE_NECTAR);
        else if (pad.b) choose(Ball.Type.RED_NECTAR);

        telemetry.addData("AFTER PLAY", "THE ROBOT DRIVES BY ITSELF");
        telemetry.addData("Collects", wanted);
        telemetry.addData("Change it", "A = only pollen, X = add blue nectar, B = add red nectar");
        telemetry.addData("Camera", camera.getState());
        telemetry.addData("In view", "%d pollen, %d red, %d blue", camera.count(Ball.Type.POLLEN),
                camera.count(Ball.Type.RED_NECTAR), camera.count(Ball.Type.BLUE_NECTAR));
    }

    private void choose(Ball.Type nectar) {
        wanted.clear();
        wanted.add(Ball.Type.POLLEN);
        if (nectar != null) wanted.add(nectar);
    }

    @Override
    public void startTele() {
        for (Ball.Type type : wanted) trackers.add(new PollenTracker(type));
        chaser = new BallChaser(wanted, MAX_BALLS, MAX_SEC);
        camera.recordRun(5, 300);
    }

    @Override
    public void loopTele() {
        if (isTouched(Common.gamepad1.get()) || isTouched(Common.gamepad2.get())) chaser.finish("someone touched a gamepad");

        List<Ball> balls = camera.getBalls();
        int inside = 0, unsure = 0;
        for (PollenTracker tracker : trackers) {
            tracker.update(balls, chaser.intakeOn, getRuntime());
            inside += tracker.getInside();
            unsure += tracker.getUnsure();
        }
        chaser.update(balls, inside, unsure, getRuntime());

        drive.move(chaser.forward, 0, chaser.turn);
        double power = chaser.intakeOn ? 1 : 0;
        intake.intake(power);
        intake.transfer(power);

        if (chaser.getState() != lastState) camera.logRun("state " + chaser.getState() + " " + chaser.getReason());
        lastState = chaser.getState();

        display("Doing", chaser.getState() + (chaser.getReason().isEmpty() ? "" : ": " + chaser.getReason()));
        display("BALLS INSIDE", inside);
        display("Not sure yet", unsure);
        display("Collects", wanted);
        display("Camera", camera.getState());
    }

    private static boolean isTouched(Gamepad pad) {
        return Math.abs(pad.left_stick_x) > 0.2 || Math.abs(pad.left_stick_y) > 0.2
                || Math.abs(pad.right_stick_x) > 0.2 || Math.abs(pad.right_stick_y) > 0.2
                || pad.left_trigger > 0.2 || pad.right_trigger > 0.2
                || pad.a || pad.b || pad.x || pad.y || pad.left_bumper || pad.right_bumper
                || pad.dpad_up || pad.dpad_down || pad.dpad_left || pad.dpad_right;
    }

    @Override
    public void stopTele() {
        drive.move(0, 0, 0);
        intake.intake(0);
        intake.transfer(0);
        camera.stopRecording();
    }
}
