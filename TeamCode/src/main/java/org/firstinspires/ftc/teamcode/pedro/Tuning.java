package org.firstinspires.ftc.teamcode.pedro;

import com.pedropathing.revhub.drivetrains.Mecanum;
import com.pedropathing.tuning.autotune.Procedure;
import com.pedropathing.tuning.autotune.Tuner;

import org.firstinspires.ftc.teamcode.pedro.procedures.MecanumTuner;
import org.firstinspires.ftc.teamcode.pedro.procedures.Tests;
import org.firstinspires.ftc.teamcode.pedro.procedures.TwoWheelTuner;

import auto.PedroConstants;

/**
 * The Pedro Pathing tuners. Join the robot's Wi-Fi on a computer and open http://192.168.43.1:10158
 * The robot moves when you click Continue on that page, not when you press Play. E-STOP is at the top of the page.
 * The files in procedures are Pedro's own, from their Quickstart.
 */
public class Tuning {

    /** 1. Spins one motor at a time, so put the robot on blocks. Compare the result with PedroConstants.DRIVE. */
    @Tuner
    public static Procedure mecanumTuner() {
        return new MecanumTuner();
    }

    /** 2. Push the robot by hand. No motors run. The result goes into PedroConstants.ODOMETRY. */
    @Tuner
    public static Procedure twoWheelTuner() {
        return new TwoWheelTuner();
    }

    // 3. ForesightTuner isn't here yet on purpose. It drives the robot by itself using the odometry,
    //    so with the placeholder numbers the robot could run away. Add it once ODOMETRY has the real ones.

    /** Only the Driving Test works for now. The others need the odometry. */
    @Tuner
    public static Procedure tests() {
        return new Tests(hardwareMap -> new Mecanum(hardwareMap, PedroConstants.DRIVE), null, null);
    }
}
