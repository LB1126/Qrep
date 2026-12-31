package auto;

import com.pedropathing.api.Paths;
import com.pedropathing.api.PoseFactory;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;

/**
 * The paths for the shooting autos. All numbers are for red: x and y in inches, heading in degrees.
 * Blue is the same thing seen from the other side: x and y are both flipped, so the robot also faces the other way.
 */
public class ShootingPaths {

    private static final double MIDDLE = 72; // The middle of the field, in x and in y.

    public final Pose start;
    private final Pose path1Control1, path1Control2, point1, point3, point4, point5, point6;
    private final Pose path7Control1, path7Control2, point7;

    public ShootingPaths(boolean blue) {
        PoseFactory pose = PoseFactory.degrees();
        if (blue) pose = pose.mirrorAroundPoint(MIDDLE, MIDDLE);

        start = pose.of(70.5, 13.5481, 90);
        path1Control1 = pose.of(69.1985, 18.642, 0); // Control points only bend the path, so their heading does nothing.
        path1Control2 = pose.of(32.868, 21.4158, 0);
        point1 = pose.of(18, 8.5, 180);
        point3 = pose.of(10, 8.5, 180);
        point4 = pose.of(47.25, 130, 270);
        point5 = pose.of(14, 47.25, 180);
        point6 = pose.of(47.25, 130, 270);
        path7Control1 = pose.of(47.2619, 104.7873, 0);
        path7Control2 = pose.of(31.4538, 94.1493, 0);
        point7 = pose.of(10, 95.25, 0);
    }

    /** In the order we drive them. There's no path 2: it started and ended at point 1, and Pedro can't follow that. */
    public Path[] all() { return new Path[] {path1(), path3(), path4(), path5(), path6(), path7()}; }

    private Path path1() { return Paths.curve(start, path1Control1, path1Control2, point1).linear(start, point1); }
    private Path path3() { return Paths.line(point1, point3).constant(point3); }
    private Path path4() { return Paths.line(point3, point4).linear(point3, point4); }
    private Path path5() { return Paths.line(point4, point5).linear(point4, point5); }
    private Path path6() { return Paths.line(point5, point6).linear(point5, point6); }
    private Path path7() { return Paths.curve(point6, path7Control1, path7Control2, point7).linear(point6, point7); }
}
