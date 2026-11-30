import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Offline harness for the pure axis logic inside {@link com.philco.ultra777.home.PadRawInput}:
 * HAT0 debounce, direction latch and the deadzone/hysteresis mapping.
 *
 * <p>The device run proved ABS_X injection moving focus, but injected ABS_HAT0X events are
 * visible in `getevent` and never reach the app reader, so the HAT path cannot be exercised
 * on this panel. These checks cover that logic on the JVM instead.</p>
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
        hatDebounce();
        directionLatch();
        axisDirection();
        System.out.println("RESULT " + (failures == 0 ? "ALL PASS" : "FAIL") + " (" + checks
                + " checks, " + failures + " failures)");
        if (failures != 0) System.exit(1);
    }

    private static void hatDebounce() throws Exception {
        Class<?> cls = Class.forName("com.philco.ultra777.home.PadRawInput$HatDebounce");
        Constructor<?> ctor = cls.getDeclaredConstructor();
        ctor.setAccessible(true);
        Method offer = cls.getDeclaredMethod("offer", int.class, long.class);
        Method expire = cls.getDeclaredMethod("expire", long.class);
        Method isPending = cls.getDeclaredMethod("isPending");
        Method deadline = cls.getDeclaredMethod("deadline");
        offer.setAccessible(true);
        expire.setAccessible(true);
        isPending.setAccessible(true);
        deadline.setAccessible(true);

        Object hat = ctor.newInstance();
        check("hat center is neutral", (Integer) offer.invoke(hat, 0, 100L) == 0);
        check("single press is not confirmed yet", (Integer) offer.invoke(hat, 1, 1000L) == 0);
        check("single press is pending", (Boolean) isPending.invoke(hat));
        long dl = (Long) deadline.invoke(hat);
        check("pending deadline is press+30ms", dl == 1030L);
        check("pending expires after 30ms", (Integer) expire.invoke(hat, 1029L) == 0);
        check("expired press confirms", (Integer) expire.invoke(hat, 1030L) == 1);
        check("confirmed press clears pending", !((Boolean) isPending.invoke(hat)));
        check("release confirms zero immediately", (Integer) offer.invoke(hat, 0, 1040L) == 0);
        check("release clears pending", !((Boolean) isPending.invoke(hat)));

        Object hat2 = ctor.newInstance();
        offer.invoke(hat2, -1, 2000L);
        check("two equal reads confirm without waiting",
                (Integer) offer.invoke(hat2, -1, 2010L) == -1);

        Object hat3 = ctor.newInstance();
        offer.invoke(hat3, 1, 3000L);
        check("contradicted press is dropped", (Integer) expire.invoke(hat3, 3010L) == 0);
        check("contradicted press is not confirmed",
                (Integer) offer.invoke(hat3, 0, 3011L) == 0);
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
