package vision;

import com.qualcomm.robotcore.util.RobotLog;

import java.util.ArrayList;
import java.util.List;

/**
 * Follows every pollen the camera sees on the field, and works out how many are inside the robot.
 * A pollen that was right in front of the running intake and is now gone must be inside.
 *
 * The rubber tubes often hide a pollen for a moment, which looks the same as taking it in. So:
 *   1. A spot only counts as a pollen after we've seen it a few times. This ignores flickers.
 *   2. We guess where a hidden pollen should be by now, so we know it's the same one when it shows up again.
 *   3. If it was heading into the intake when it disappeared, that counts too, even if it wasn't quite there yet.
 *   4. A pollen can't appear out of nowhere. If one does, it's one we wrongly thought was inside, so we take it back.
 */
public class PollenTracker {

    // Distances are in pixels. The picture is 320 wide and 240 high, and y = 240 is the bottom, closest to us.
    public static double INTAKE_Y = 155, INTAKE_SIDE = 70; // The intake is below INTAKE_Y, this far from the sides.
    public static double FAR_Y = 130, EDGE = 40;           // New pollen come from above FAR_Y or from the sides.

    public static int MIN_SEEN = 3;           // How many times we must see a pollen before we believe it.
    public static double WAIT_SEC = 0.85;     // How long it must be gone from the intake before it's inside.
    public static double FORGET_SEC = 1;      // How long we remember a pollen that disappeared somewhere else.
    public static double TAKE_BACK_SEC = 4;   // How long after it went in we can still take a pollen back.
    public static double NEAR = 30, SPEED = 260, MAX_MOVE = 110; // How far a pollen can be from where we expect it.
    public static double GUESS_SEC = 0.2;     // How far ahead we guess. Longer guesses are too wild.
    public static double AHEAD_SEC = 0.2;     // It was heading in if it would be at the intake this soon,
    public static double ALMOST = 60;         // and we last saw it at most this far above the intake.
    public static double SAME_POLLEN = 25;    // A tube can split one pollen into two spots this close together.

    private static class Track {
        double x, y, xSpeed, ySpeed; // Speeds in pixels per second.
        double firstSeen, lastSeen;
        int seen;
        boolean fromNowhere; // It first showed up where new pollen can't come from.
        boolean intakeOn;    // When we last saw it.
        boolean matched;
    }

    private static final double NECTAR_MAX_Y = 190; // Blue robot parts lower than this look like nectar.

    private final Ball.Type type;
    private final List<Track> tracks = new ArrayList<>();       // On the field.
    private final List<Double> wentIn = new ArrayList<>();      // When the last few went inside.
    private List<Ball> lastBalls;
    private int inside, unsure, onField;

    public PollenTracker() { this(Ball.Type.POLLEN); }

    /** Can also follow nectar, in the same way. */
    public PollenTracker(Ball.Type type) { this.type = type; }

    /** How many pollen we think are inside the robot. */
    public int getInside() { return inside; }

    /** Pollen that just disappeared at the intake. They're inside soon, unless they show up again. */
    public int getUnsure() { return unsure; }

    /** Pollen in view right now. */
    public int getOnField() { return onField; }

    /** Call this when you know how many are inside, such as 0 after emptying the robot. */
    public void setInside(int pollen) {
        inside = pollen;
        unsure = 0;
        wentIn.clear();
        tracks.clear();
    }

    /** Call every loop with the time in seconds. */
    public void update(List<Ball> balls, boolean intakeOn, double now) {
        if (balls == null || balls == lastBalls) return; // No new picture yet.
        lastBalls = balls;

        List<Ball> left = getPollen(balls);
        for (Track track : tracks) track.matched = false;
        match(left, intakeOn, now);
        for (Ball ball : left) {
            Track track = new Track();
            track.x = ball.x;
            track.y = ball.y;
            track.firstSeen = track.lastSeen = now;
            track.fromNowhere = ball.y > FAR_Y && ball.x > EDGE && ball.x < BallCamera.WIDTH - EDGE;
            see(track, ball, intakeOn, now);
            tracks.add(track);
        }
        explainNewPollen(now);
        checkGone(now);
    }

    /** Only the pollen. When two spots at the intake are really one, keeps the bigger one. */
    private List<Ball> getPollen(List<Ball> balls) {
        List<Ball> pollen = new ArrayList<>();
        for (Ball ball : balls) {
            if (ball.type != type || (type != Ball.Type.POLLEN && ball.y > NECTAR_MAX_Y)) continue;
            boolean same = false;
            for (int i = 0; i < pollen.size() && !same; i++) {
                Ball other = pollen.get(i);
                same = isAtIntake(ball.x, ball.y) && isAtIntake(other.x, other.y)
                        && Math.hypot(ball.x - other.x, ball.y - other.y) < SAME_POLLEN;
                if (same && ball.radius > other.radius) pollen.set(i, ball);
            }
            if (!same) pollen.add(ball);
        }
        return pollen;
    }

    /** Finds which spot is which pollen, closest first. Takes the matched ones out of the list. */
    private void match(List<Ball> balls, boolean intakeOn, double now) {
        while (true) {
            Track bestTrack = null;
            Ball bestBall = null;
            double best = Double.MAX_VALUE;
            for (Track track : tracks) {
                if (track.matched) continue;
                double gone = now - track.lastSeen, ahead = Math.min(gone, GUESS_SEC);
                double x = track.x + track.xSpeed * ahead, y = track.y + track.ySpeed * ahead;
                for (Ball ball : balls) {
                    double distance = Math.hypot(ball.x - x, ball.y - y);
                    if (distance > Math.min(MAX_MOVE, NEAR + SPEED * gone)) continue;
                    double score = distance + 40 * gone; // Prefers pollen we just saw.
                    if (score < best) {
                        best = score;
                        bestTrack = track;
                        bestBall = ball;
                    }
                }
            }
            if (bestTrack == null) return;
            see(bestTrack, bestBall, intakeOn, now);
            balls.remove(bestBall);
        }
    }

    private static void see(Track track, Ball ball, boolean intakeOn, double now) {
        double time = now - track.lastSeen;
        if (time > 0) {
            double part = Math.min(1, time / 0.15); // Smooths the speed, because spots jump around a little.
            track.xSpeed += part * ((ball.x - track.x) / time - track.xSpeed);
            track.ySpeed += part * ((ball.y - track.y) / time - track.ySpeed);
        }
        track.x = ball.x;
        track.y = ball.y;
        track.lastSeen = now;
        track.intakeOn = intakeOn;
        track.matched = true;
        track.seen++;
    }

    /** A pollen that came from nowhere is one that we lost, or one that we thought was inside. */
    private void explainNewPollen(double now) {
        for (Track track : new ArrayList<>(tracks)) {
            if (!track.fromNowhere || track.seen < MIN_SEEN) continue;
            track.fromNowhere = false;
            Track lost = null;
            for (Track other : tracks) {
                if (other.matched || other.seen < MIN_SEEN || other.lastSeen > track.firstSeen) continue;
                if (lost == null || distance(other, track) < distance(lost, track)) lost = other;
            }
            if (lost != null) {
                tracks.remove(lost);
            } else if (!wentIn.isEmpty() && inside > 0) {
                wentIn.remove(wentIn.size() - 1);
                inside--;
                log("came back", track);
            }
        }
    }

    private void checkGone(double now) {
        while (!wentIn.isEmpty() && now - wentIn.get(0) > TAKE_BACK_SEC) wentIn.remove(0);
        unsure = onField = 0;
        for (Track track : new ArrayList<>(tracks)) {
            double gone = now - track.lastSeen;
            boolean real = track.seen >= MIN_SEEN;
            if (track.matched) {
                if (real) onField++;
            } else if (!real) {
                if (gone > 0.3) tracks.remove(track); // Only a flicker.
            } else if (track.intakeOn && wasGoingIn(track)) {
                if (gone < WAIT_SEC) {
                    unsure++;
                } else {
                    inside++;
                    wentIn.add(now);
                    tracks.remove(track);
                    log("went in", track);
                }
            } else if (gone > FORGET_SEC) {
                tracks.remove(track);
            }
        }
    }

    private static boolean wasGoingIn(Track track) {
        if (isAtIntake(track.x, track.y)) return true;
        return track.y > INTAKE_Y - ALMOST
                && isAtIntake(track.x + track.xSpeed * AHEAD_SEC, track.y + track.ySpeed * AHEAD_SEC);
    }

    private static boolean isAtIntake(double x, double y) {
        return y > INTAKE_Y && x > INTAKE_SIDE && x < BallCamera.WIDTH - INTAKE_SIDE;
    }

    private static double distance(Track a, Track b) { return Math.hypot(a.x - b.x, a.y - b.y); }

    private void log(String what, Track track) {
        RobotLog.ii("PollenTracker", "%s at x=%.0f y=%.0f, inside=%d", what, track.x, track.y, inside);
    }
}
