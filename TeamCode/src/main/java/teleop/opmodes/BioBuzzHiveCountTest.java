package teleop.opmodes;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import vision.HiveCamera;

/**
 * Only tests if the front webcam counts the pollen and nectar in the raised hive cells correctly.
 * Doesn't use the Limelight or any motors.
 * Point the webcam at a raised cell from 2 to 4 feet away and compare the numbers with the real balls.
 * Before Play, "Camera Stream" on the Driver Station shows a dot on every ball it counts.
 * After Play, it saves a picture every second for 30 seconds, for tuning.
 */
@TeleOp(name = "BioBuzz Hive Count Test", group = "Qbit")
public class BioBuzzHiveCountTest extends OpMode {

    private static final double OLD = 1; // Seconds.

    private HiveCamera hive;

    @Override
    public void init() {
        hive = new HiveCamera();
        hive.start(hardwareMap, "Webcam 1");
    }

    @Override
    public void init_loop() { show(); }

    @Override
    public void start() { hive.savePictures(1, 30); }

    @Override
    public void loop() { show(); }

    private void show() {
        telemetry.addData("Webcam", "%s, %.0f pictures a second", hive.getState(), hive.getSpeed());
        showHive("RED HIVE", hive.getReading(HiveCamera.Hive.RED));
        showHive("BLUE HIVE", hive.getReading(HiveCamera.Hive.BLUE));
        telemetry.addData("Pictures", hive.getPictureStatus());
    }

    private void showHive(String name, HiveCamera.Reading reading) {
        if (reading == null) {
            telemetry.addData(name, "not seen, get closer or aim higher");
            return;
        }
        boolean old = reading.age() > OLD;
        telemetry.addData(name, old ? "LOST, last seen " + Math.round(reading.age()) + " s ago" : "counting");
        telemetry.addData("  Pollen", reading.pollen);
        telemetry.addData("  Red nectar", reading.redNectar);
        telemetry.addData("  Blue nectar", reading.blueNectar);
        telemetry.addData("  Total", reading.total());
        telemetry.addData("  Tags seen", "%d of 4 (%s)", reading.tags, reading.cell);
    }
}
