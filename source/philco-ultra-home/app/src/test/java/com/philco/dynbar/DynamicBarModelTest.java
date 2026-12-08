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

    @Test public void volumeBumpShowsVolumeAndRestoresPreviousMode() {
        DynamicBarModel model = new DynamicBarModel();
        model.setMode(DynamicBarModel.MODE_WIFI);
        model.setVol(70);
        assertEquals(70, model.vol);
        assertEquals(DynamicBarModel.MODE_VOLUME, model.mode);
        assertTrue(model.expanded);
        model.restore();
        assertEquals(DynamicBarModel.MODE_WIFI, model.mode);
        assertFalse(model.expanded);
    }

    @Test public void onlyModesWithRealDataExist() {
        assertEquals(12, DynamicBarModel.MODE_COUNT);
        assertEquals(DynamicBarModel.MODE_EQ, DynamicBarModel.MODE_COUNT - 1);
    }
}
