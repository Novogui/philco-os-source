import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Offline harness for the pure axis logic inside {@link com.philco.ultra777.home.PadRawInput}:
 * HAT0 tap/hold mapping (REV12), direction latch and the deadzone/hysteresis mapping.
 *
 * <p>REV12 removed the HAT debounce: the pad/kernel may deliver a tap as press+release in the
 * same report (1 then 0), and the old debounce dropped the whole step. The tap checks below
 * pin that a press+release produces exactly one step, and that a held HAT emits once.</p>
 *
 * <pre>
 * javac -encoding UTF-8 -cp &lt;android.jar&gt; -d out PadRawInput.java PadAxisLogicHarness.java
 * java -cp out;&lt;android.jar&gt; com.philco.ultra777.home.PadAxisLogicHarness
 * </pre>
 */
public final class PadAxisLogicHarness {

    private static int checks;
    private static int failures;

    public static void main(String[] args) throws Exception {
        hatTap();
        directionLatch();
        axisDirection();
        System.out.println("RESULT " + (failures == 0 ? "ALL PASS" : "FAIL") + " (" + checks
                + " checks, " + failures + " failures)");
        if (failures != 0) System.exit(1);
    }

    /**
     * REV12: o HAT chega cru ao latch, então um toque (1 seguido de 0, como o kernel
     * entrega press+release no mesmo report) tem de virar um passo e parar — não sumir.
     */
    private static void hatTap() throws Exception {
        Class<?> cls = Class.forName("com.philco.ultra777.home.PadRawInput$DirectionLatch");
        Constructor<?> ctor = cls.getDeclaredConstructor();
        ctor.setAccessible(true);
        Method offer = cls.getDeclaredMethod("offer", int.class, int.class, long.class,
                int[].class, int.class);
        offer.setAccessible(true);

        Object right = ctor.newInstance();
        int[] out = new int[6];
        check("hat tap press dispatches one step",
                (Integer) offer.invoke(right, 1, 0, 1000L, out, 0) == 1 && out[0] == 1);
        check("hat tap release stops the step",
                (Integer) offer.invoke(right, 0, 0, 1010L, out, 0) == 1
                        && out[0] == 0 && out[1] == 0);
        check("tap does not repeat after release",
                (Integer) offer.invoke(right, 0, 0, 1100L, out, 0) == 0);

        Object left = ctor.newInstance();
        int[] leftOut = new int[6];
        check("hat tap left dispatches negative step",
                (Integer) offer.invoke(left, -1, 0, 2000L, leftOut, 0) == 1 && leftOut[0] == -1);
        check("hat tap left release stops",
                (Integer) offer.invoke(left, 0, 0, 2010L, leftOut, 0) == 1 && leftOut[0] == 0);

        Object hold = ctor.newInstance();
        int[] holdOut = new int[6];
        check("held hat dispatches once",
                (Integer) offer.invoke(hold, 0, 1, 3000L, holdOut, 0) == 1 && holdOut[1] == 1);
        check("held hat reading again is deduped",
                (Integer) offer.invoke(hold, 0, 1, 3100L, holdOut, 0) == 0);
        check("held hat release stops",
                (Integer) offer.invoke(hold, 0, 0, 3200L, holdOut, 0) == 1 && holdOut[1] == 0);
    }

    private static void directionLatch() throws Exception {
        Class<?> cls = Class.forName("com.philco.ultra777.home.PadRawInput$DirectionLatch");
        Constructor<?> ctor = cls.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object latch = ctor.newInstance();
        Method offer = cls.getDeclaredMethod("offer", int.class, int.class, long.class,
                int[].class, int.class);
        Method fire = cls.getDeclaredMethod("fire", long.class, int[].class);
        Method curDx = cls.getDeclaredMethod("curDx");
        Method hasPending = cls.getDeclaredMethod("hasPending");
        Method deadline = cls.getDeclaredMethod("deadline");
        offer.setAccessible(true);
        fire.setAccessible(true);
        curDx.setAccessible(true);
        hasPending.setAccessible(true);
        deadline.setAccessible(true);

        int[] out = new int[6];
        check("first direction dispatches immediately",
                (Integer) offer.invoke(latch, 1, 0, 1000L, out, 0) == 1 && out[0] == 1);
        check("same direction is deduped",
                (Integer) offer.invoke(latch, 1, 0, 1100L, out, 0) == 0);

        out = new int[6];
        check("direction change inside 200ms is latched",
                (Integer) offer.invoke(latch, 0, 1, 1150L, out, 0) == 0);
        check("latched direction is pending", (Boolean) hasPending.invoke(latch));
        check("latch deadline is change+200ms",
                ((Long) deadline.invoke(latch)) == 1200L);
        check("latch fires after the window", (Boolean) fire.invoke(latch, 1200L, out));
        check("fired direction is the latched one", out[0] == 0 && out[1] == 1);
        check("current direction updated", (Integer) curDx.invoke(latch) == 0);

        out = new int[6];
        check("stop is immediate", (Integer) offer.invoke(latch, 0, 0, 1210L, out, 0) == 1);
        check("stop dispatches zero", out[0] == 0 && out[1] == 0);

        Object young = ctor.newInstance();
        int[] youngOut = new int[6];
        offer.invoke(young, 1, 0, 5000L, youngOut, 0);
        offer.invoke(young, -1, 0, 5050L, youngOut, 0); // 50ms < FLUSH_MIN_MS
        check("young held press is discarded on stop",
                (Integer) offer.invoke(young, 0, 0, 5060L, youngOut, 0) == 1);
        check("discarded press does not emit the held direction",
                youngOut[0] == 0 && youngOut[1] == 0);
    }

    private static void axisDirection() throws Exception {
        Method dir = Class.forName("com.philco.ultra777.home.PadRawInput")
                .getDeclaredMethod("axisDirection", int.class, int.class, int.class, int.class);
        dir.setAccessible(true);

        check("deadzone centre is zero", (Integer) dir.invoke(null, 0, 0, 128, 0) == 0);
        check("hat wins over stick", (Integer) dir.invoke(null, -1, 0, 128, 0) == -1);
        check("stick right crosses deadzone (70 of 128)",
                (Integer) dir.invoke(null, 0, 90, 128, 0) == 1);
        check("stick right below deadzone is ignored",
                (Integer) dir.invoke(null, 0, 40, 128, 0) == 0);
        check("hysteresis keeps right between release and deadzone",
                (Integer) dir.invoke(null, 0, 50, 128, 1) == 1);
        check("hysteresis releases below 40",
                (Integer) dir.invoke(null, 0, 20, 128, 1) == 0);
        check("signed profile deadzone scales (70 of 8192)",
                (Integer) dir.invoke(null, 0, 5000, 8192, 0) == 1);
    }

    private static void check(String label, boolean ok) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + label);
        } else {
            System.out.println("PASS " + label);
        }
    }
}
