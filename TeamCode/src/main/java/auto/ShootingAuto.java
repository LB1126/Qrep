package auto;

import com.pedropathing.follower.Follower;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;

/**
 * Drives the shooting paths one after the other. RedShootingAuto and BlueShootingAuto only choose the side.
 * It only drives for now: it doesn't shoot or run the intake yet.
 */
public abstract class ShootingAuto extends OpMode {

    // It stops for good if something is wrong with the odometry, such as an unplugged cable or a wrong direction.
    private static final double STUCK_SEC = 0.5, STUCK_INCHES = 1;  // It must move this far in this time,
    private static final double CLOSE = 6;                          // unless it's this close to the end of the path.
    private static final double LOST_INCHES = 12;                   // Farthest it can be from the path.

    private final boolean blue;
    private Follower follower;
    private Path[] paths;
    private int next;        // Which path comes next.
    private String problem;  // Why it stopped, or null.
    private Pose lastMoved;
    private double lastMovedTime;

    protected ShootingAuto(boolean blue) { this.blue = blue; }

    @Override
    public void init() {
        if (!PedroConstants.ODOMETRY_READY) {
            problem = "The odometry isn't set up yet. See ODOMETRY_READY in PedroConstants.";
            return;
        }
        ShootingPaths shootingPaths = new ShootingPaths(blue);
        paths = shootingPaths.all();
        follower = PedroConstants.createFollower(hardwareMap);
        follower.setPose(shootingPaths.start);
    }

    /** Push the robot by hand here to check that x, y and heading change the right way. No motors run. */
    @Override
    public void init_loop() {
        if (follower != null) follower.update();
        show();
    }

    @Override
    public void start() {
        if (follower != null) follower.setPose(new ShootingPaths(blue).start); // Forget how it was moved during Init.
    }

    @Override
    public void loop() {
        if (follower != null && problem == null) {
            follower.update();
            checkOdometry();
            if (problem != null) {
                follower.stop();
                follower.update(); // This is what turns the motors off.
            } else if (next < paths.length && !follower.isBusy()) {
                follower.follow(paths[next++]);
                lastMoved = null;
            }
        }
        show();
    }

    private void checkOdometry() {
        if (!follower.following()) return;
        Pose pose = follower.pose();
        if (lastMoved == null || pose.distance(lastMoved) > STUCK_INCHES) {
            lastMoved = pose;
            lastMovedTime = time;
        } else if (time - lastMovedTime > STUCK_SEC && follower.distanceToEndpoint() > CLOSE) {
            problem = "STOPPED: it's stuck, or the odometry doesn't see it moving.";
        }
        Pose onPath = follower.closestPose();
        if (onPath != null && pose.distance(onPath) > LOST_INCHES) problem = "STOPPED: it's too far from the path.";
    }

    private void show() {
        telemetry.addData("Side", blue ? "BLUE" : "RED");
        if (problem != null) telemetry.addData("PROBLEM", problem);
        if (follower == null) return;
        Pose pose = follower.pose();
        telemetry.addData("Path", "%d of %d", next, paths.length);
        telemetry.addData("Position", "x %.1f, y %.1f, heading %.0f", pose.x(), pose.y(), Math.toDegrees(pose.heading()));
    }
}
