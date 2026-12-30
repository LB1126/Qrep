package teleop.opmodes;

import static robotparts.RobotConfig.drive;
import static robotparts.RobotConfig.intake;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import org.firstinspires.ftc.vision.VisionPortal.StreamFormat;

import global.Common;
import teleop.Tele;
import teleop.teleutil.Button;
import vision.Ball;
import vision.BallCamera;
import vision.PollenTracker;

/**
 * Follows the pollen on the field with the front camera, and shows how many are inside the robot.
 * When a pollen right in front of the running intake disappears, we have it.
 *
 * Before Play no motors run, so you can try out camera positions and move balls by hand.
 * AFTER PLAY THE ROBOT CAN MOVE. Gamepad 1, always in slow mode:
 *   right stick moves, left stick turns
 *   hold right trigger: intake and transfer in. They stop when you let go.
 *   hold left trigger: push everything back out, and set the count to 0
 *   A: set the count to 0
 * It records for one minute after Play, to see what went wrong when the count is off.
 */
@TeleOp(name = "BioBuzz Camera Test", group = "Qbit")
public class BioBuzzCameraTest extends Tele {

    private static final double PICTURES_PER_SEC = 5;
    private static final int PICTURES = 300;
    private static final double PRESSED = 0.3; // How far a trigger must be pulled.

    private BallCamera camera;
    private PollenTracker tracker;
    private int lastInside;

    @Override
    public void initTele() {
        tracker = new PollenTracker();
        lastInside = 0;
        camera = new BallCamera();
        camera.checkAll = true; // Same as BioBuzz Counter Test.
        camera.start(Common.QhardwareMap.get(), "Webcam 1", StreamFormat.MJPEG);
        gpA.onClick(Button.A, () -> tracker.setInside(0));
    }

    /** Only shows what the camera sees. No motors. */
    @Override
    public void init_loop() {
        telemetry.addData("Camera", camera.getState());
        telemetry.addData("Pollen in view", camera.count(Ball.Type.POLLEN));
        telemetry.addData("After Play", "THE ROBOT CAN MOVE");
    }

    @Override
    public void startTele() { camera.recordRun(PICTURES_PER_SEC, PICTURES); }

    @Override
    public void loopTele() {
        boolean out = gpA.lt > PRESSED, in = gpA.rt > PRESSED && !out;

        drive.moveWithSticks(gpA.ry, gpA.rx, gpA.lx, true);
        double power = out ? -1 : in ? 1 : 0;
        intake.intake(power);
        intake.transfer(power);

        if (out) tracker.setInside(0); // Every loop, so pollen on their way out aren't counted.
        else tracker.update(camera.getBalls(), in, getRuntime());

        if (tracker.getInside() != lastInside) camera.logRun("inside " + tracker.getInside());
        lastInside = tracker.getInside();

        display("POLLEN INSIDE", tracker.getInside());
        display("Not sure yet", tracker.getUnsure());
        display("Pollen on the field in view", tracker.getOnField());
        display("Intake", out ? "OUT" : in ? "IN" : "off, hold right trigger");
        display("Set to 0", "press A");
        display("Camera", camera.getState());
        display("Recording", camera.getPictureStatus());
    }

    @Override
    public void stopTele() { camera.stopRecording(); }
}
