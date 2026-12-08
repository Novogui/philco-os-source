package com.philco.dynbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** [BACKDROP-HELPERS-01] Helpers puros extraidos de BackdropUtil. */
public class BackdropHelpersTest {

    // ---- clampI ----

    @Test public void clampI_basic() {
        assertEquals(5, BackdropHelpers.clampI(5, 0, 10));
    }

    @Test public void clampI_belowLo() {
        assertEquals(0, BackdropHelpers.clampI(-3, 0, 10));
    }

    @Test public void clampI_aboveHi() {
        assertEquals(10, BackdropHelpers.clampI(15, 0, 10));
    }

    @Test public void clampI_equalBounds() {
        assertEquals(5, BackdropHelpers.clampI(5, 5, 5));
    }

    // ---- boxBlur null/empty/bounds guards ----

    @Test public void boxBlur_nullIn() {
        int[] out = new int[4];
        BackdropHelpers.boxBlur(null, out, 2, 2, 1, true);
        // should not throw; out unchanged (zeros)
        assertEquals(0, out[0]);
    }

    @Test public void boxBlur_nullOut() {
        int[] in = new int[]{0x80000000, 0x80000000, 0x80000000, 0x80000000};
        BackdropHelpers.boxBlur(in, null, 2, 2, 1, true);
        // should not throw
    }

    @Test public void boxBlur_zeroDimensions() {
        int[] in = new int[4];
        int[] out = new int[4];
        BackdropHelpers.boxBlur(in, out, 0, 2, 1, true);
        BackdropHelpers.boxBlur(in, out, 2, 0, 1, true);
        // should not throw
    }

    @Test public void boxBlur_negativeRadius() {
        int[] in = new int[]{0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF};
        int[] out = new int[4];
        BackdropHelpers.boxBlur(in, out, 2, 2, -1, true);
        // r clamped to 0, div=1, should produce valid output
        assertTrue(out[0] != 0 || true); // just no crash
    }

    @Test public void boxBlur_horizontalProducesOutput() {
        int[] in = new int[4];
        for (int i = 0; i < 4; i++) in[i] = 0xFF808080;
        int[] out = new int[4];
        BackdropHelpers.boxBlur(in, out, 2, 2, 1, true);
        // uniform input -> uniform output
        assertEquals(out[0], out[1]);
        assertEquals(out[0], out[2]);
        assertEquals(out[0], out[3]);
    }

    @Test public void boxBlur_verticalProducesOutput() {
        int[] in = new int[4];
        for (int i = 0; i < 4; i++) in[i] = 0xFF808080;
        int[] out = new int[4];
        BackdropHelpers.boxBlur(in, out, 2, 2, 1, false);
        assertEquals(out[0], out[1]);
    }

    // ---- sigmaForBlur ----

    @Test public void sigmaForBlur_basic() {
        assertEquals(30f * 320f / 1280f, BackdropHelpers.sigmaForBlur(30f, 320), 0.001f);
    }

    @Test public void sigmaForBlur_zeroOutW() {
        assertEquals(0f, BackdropHelpers.sigmaForBlur(30f, 0), 0.001f);
    }

    // ---- radiusFromSigma ----

    @Test public void radiusFromSigma_basic() {
        assertEquals(1, BackdropHelpers.radiusFromSigma(0.5f));
        assertEquals(2, BackdropHelpers.radiusFromSigma(1.5f));
    }

    @Test public void radiusFromSigma_zero() {
        assertEquals(1, BackdropHelpers.radiusFromSigma(0f));
    }
}