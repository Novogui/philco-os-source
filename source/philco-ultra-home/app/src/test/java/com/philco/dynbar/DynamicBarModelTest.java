package com.philco.dynbar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DynamicBarModelTest {

    @Test public void noRealQueueShowsHonestEmptyState() {
        DynamicBarModel model = new DynamicBarModel();
        model.setPlaybackState(false, 0, -1f, null);
        assertEquals("Nenhuma música", model.tracks[model.track].title);
        assertEquals("Abra Música", model.tracks[model.track].artist);
        assertFalse(model.playing);
    }

    @Test public void realQueueReplacesEmptyStateAndClampsIndex() {
        DynamicBarModel model = new DynamicBarModel();
        model.setPlaybackState(true, 99, 12f,
                new DynamicBarModel.Track[]{new DynamicBarModel.Track("A", "B", 30)});
        assertEquals("A", model.tracks[0].title);
        assertEquals(0, model.track);
        assertTrue(model.playing);
        assertEquals(12f, model.pos, 0.01f);
    }

    @Test public void sourceIndexTracksFirmwareWithoutFakeSwitch() {
        DynamicBarModel model = new DynamicBarModel();
        model.setSources(new String[]{"TV", "HDMI 1", "HDMI 2", "AV", "USB"});
        model.setSourceIndex(3);
        assertEquals(3, model.src);
        model.setSourceIndex(99);
        assertEquals(4, model.src);
    }

    @Test public void transferModeDoesNotAdvanceFakeProgress() {
        DynamicBarModel model = new DynamicBarModel();
        model.setMode(DynamicBarModel.MODE_TRANSFER);
        float before = model.xfer;
        model.tick(5f);
        assertEquals(before, model.xfer, 0.001f);
    }
}
