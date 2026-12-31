package vision;

import java.util.List;
import java.util.Set;

/**
 * Decides how to drive to the balls the camera sees and take them in, without a driver.
 * It only decides: the OpMode reads forward, turn and intakeOn and moves the motors.
 *
 *   SEARCHING   turn slowly until we see a ball we want
 *   CHASING     turn toward it and drive to it
 *   TAKING_IN   it disappeared at the intake, so keep going a little with the intake on
 *   BACKING_UP  something is wrong here, such as the other alliance's nectar, so get away from it
 *   DONE        stop for good
 */
public class BallChaser {

    public enum State { SEARCHING, CHASING, TAKING_IN, BACKING_UP, DONE }

    // Motor powers, 0 to 1. Slow on purpose. Not tuned on the robot yet.
    public static double FORWARD = 0.3, TAKE_IN = 0.2, BACK = 0.25, TURN = 0.25, SEARCH = 0.18;
    public static double AIM = 0.6;          // How hard it turns toward a ball.

    // Pixels. The picture is 320 wide and 240 high, and y = 240 is the bottom, closest to us.
    public static double FARTHEST_Y = 80;    // Balls above this are too far away, or not on the floor at all.
    public static double INTAKE_ON_Y = 110;  // Runs the intake once a ball is lower than this.
    public static double AT_INTAKE_Y = 140;  // A ball that disappears below this is probably going in.
    public static double INTAKE_SIDE = 70;   // The intake is this far from the sides of the picture.
    public static double SAME_BALL = 50;     // Farthest a ball moves between pictures.
    public static double TOO_CLOSE = 45;     // Leaves a ball alone if a wrong one is this close to it.
    public static double NECTAR_MAX_Y = 190; // Blue robot parts lower than this look like nectar.

    // Seconds.
    public static double TAKE_IN_SEC = 1.2;
    public static double BACK_SEC = 0.7;
    public static double LOST_SEC = 0.25;    // A ball can flicker this long before we say it's gone.
    public static double NO_PROGRESS_SEC = 2; // Gives up on a ball that doesn't get closer.
    public static double DRIVE_LIMIT = 4;    // The longest it drives forward in one go, so a rolling ball can't lead it far away.
    public static double SEARCH_LIMIT = 10;  // Stops if it finds nothing for this long.
    public static double OLD_PICTURE = 0.3, CAMERA_LIMIT = 2; // Stands still, then stops for good, without new pictures.

    /** What to do now. A positive turn is to the right. */
    public double forward, turn;
    public boolean intakeOn;

    private final Set<Ball.Type> wanted;
    private final int maxBalls;
    private final double maxSec;

    private State state = State.SEARCHING;
    private String reason = ""; // Why it's done.
    private double driveStart; // When it last started to drive forward after searching.
    private double startTime = -1, stateTime, lastPicture, lastSeen, lastProgress, closestY;
    private double targetX = 160, targetY; // Where we last saw the ball we're chasing.
    private double searchSide = 1;          // 1 turns right, -1 turns left.
    private List<Ball> lastBalls;

    public BallChaser(Set<Ball.Type> wanted, int maxBalls, double maxSec) {
        this.wanted = wanted;
        this.maxBalls = maxBalls;
        this.maxSec = maxSec;
    }

    public State getState() { return state; }

    public String getReason() { return reason; }

    /** Stops for good. */
    public void finish(String why) {
        if (state != State.DONE) reason = why;
        state = State.DONE;
        forward = turn = 0;
        intakeOn = false;
    }

    /** Call every loop, with how many balls are inside, how many we're not sure about yet, and the time in seconds. */
    public void update(List<Ball> balls, int inside, int unsure, double now) {
        if (state == State.DONE) return;
        if (startTime < 0) startTime = stateTime = lastPicture = now;
        if (now - startTime > maxSec) finish("time is up");
        else if (inside >= maxBalls) finish("we have " + inside + " balls");
        if (state == State.DONE) return;

        if (balls == lastBalls) { // No new picture. Never drive on an old one for long.
            if (now - lastPicture > CAMERA_LIMIT) finish("the camera stopped");
            else if (now - lastPicture > OLD_PICTURE) forward = turn = 0;
            return;
        }
        lastBalls = balls;
        lastPicture = now;

        if (inside + unsure >= maxBalls) { // Maybe full. Wait until we're sure, so we never get too many.
            set(0, 0, true);
            lastSeen = lastProgress = stateTime = now; // But not driveStart, or this could make DRIVE_LIMIT useless.
            return;
        }
        if (state != State.BACKING_UP && isWrongBallAtIntake(balls)) go(State.BACKING_UP, now);
        if ((state == State.CHASING || state == State.TAKING_IN) && now - driveStart > DRIVE_LIMIT) go(State.BACKING_UP, now);
        switch (state) {
            case SEARCHING: search(balls, now); break;
            case CHASING: chase(balls, now); break;
            case TAKING_IN: takeIn(balls, now); break;
            case BACKING_UP: backUp(now); break;
            default: break;
        }
    }

    private void go(State newState, double now) {
        state = newState;
        stateTime = now;
    }

    private void search(List<Ball> balls, double now) {
        Ball ball = findClosest(balls);
        if (ball != null) {
            driveStart = now;
            startChasing(ball, now);
        } else if (now - stateTime > SEARCH_LIMIT) {
            finish("no balls found");
        } else {
            set(0, searchSide * SEARCH, false);
        }
    }

    private void startChasing(Ball ball, double now) {
        go(State.CHASING, now);
        targetX = ball.x;
        targetY = closestY = ball.y;
        lastSeen = lastProgress = now;
        steer();
    }

    private void chase(List<Ball> balls, double now) {
        Ball ball = findTarget(balls);
        if (ball == null) {
            if (now - lastSeen < LOST_SEC) return; // Keep going for now.
            searchSide = targetX < 160 ? -1 : 1;   // It's probably on the side where we last saw it.
            go(targetY > AT_INTAKE_Y && isInFront(targetX) ? State.TAKING_IN : State.SEARCHING, now);
            return;
        }
        targetX = ball.x;
        targetY = ball.y;
        lastSeen = now;
        if (targetY > closestY + 6) {
            closestY = targetY;
            lastProgress = now;
        }
        if (now - lastProgress > NO_PROGRESS_SEC) go(State.BACKING_UP, now); // It's stuck, or not a ball.
        else steer();
    }

    /** Turns toward the ball, and drives slower the more it's to the side. */
    private void steer() {
        double side = (targetX - 160) / 160; // -1 to 1.
        double turnPower = Math.max(-TURN, Math.min(TURN, AIM * side));
        set(FORWARD * Math.max(0, 1 - 1.5 * Math.abs(side)), turnPower, targetY > INTAKE_ON_Y);
    }

    private void takeIn(List<Ball> balls, double now) {
        set(TAKE_IN, 0, true);
        Ball ball = findClosest(balls);
        boolean cameBack = ball != null && ball.y > AT_INTAKE_Y && now - stateTime > LOST_SEC;
        if (cameBack || (ball != null && now - stateTime > TAKE_IN_SEC)) startChasing(ball, now);
        else if (now - stateTime > TAKE_IN_SEC) go(State.SEARCHING, now);
    }

    /** Backs up first, then turns away, so it doesn't choose the same thing again. */
    private void backUp(double now) {
        double time = now - stateTime;
        if (time < BACK_SEC) set(-BACK, 0, false);
        else if (time < 2 * BACK_SEC) set(0, searchSide * TURN, false);
        else go(State.SEARCHING, now);
    }

    private void set(double forward, double turn, boolean intakeOn) {
        this.forward = forward;
        this.turn = turn;
        this.intakeOn = intakeOn;
    }

    /** The same ball as in the last picture, or null. */
    private Ball findTarget(List<Ball> balls) {
        Ball best = null;
        for (Ball ball : balls) {
            double distance = Math.hypot(ball.x - targetX, ball.y - targetY);
            if (!isGood(ball, balls) || distance > SAME_BALL) continue;
            if (best == null || distance < Math.hypot(best.x - targetX, best.y - targetY)) best = ball;
        }
        return best;
    }

    /** The easiest ball to get: close to us and not far to the side. */
    private Ball findClosest(List<Ball> balls) {
        Ball best = null;
        for (Ball ball : balls) {
            if (isGood(ball, balls) && (best == null || effort(ball) < effort(best))) best = ball;
        }
        return best;
    }

    private static double effort(Ball ball) { return 240 - ball.y + 0.5 * Math.abs(ball.x - 160); }

    private boolean isGood(Ball ball, List<Ball> balls) {
        if (!wanted.contains(ball.type) || ball.y < FARTHEST_Y || isRobotPart(ball)) return false;
        for (Ball other : balls) {
            if (isWrong(other) && Math.hypot(ball.x - other.x, ball.y - other.y) < TOO_CLOSE) return false;
        }
        return true;
    }

    private boolean isWrongBallAtIntake(List<Ball> balls) {
        for (Ball ball : balls) if (isWrong(ball) && ball.y > AT_INTAKE_Y && isInFront(ball.x)) return true;
        return false;
    }

    private boolean isWrong(Ball ball) { return !wanted.contains(ball.type) && !isRobotPart(ball); }

    private static boolean isRobotPart(Ball ball) { return ball.type != Ball.Type.POLLEN && ball.y > NECTAR_MAX_Y; }

    private static boolean isInFront(double x) { return x > INTAKE_SIDE && x < BallCamera.WIDTH - INTAKE_SIDE; }
}
