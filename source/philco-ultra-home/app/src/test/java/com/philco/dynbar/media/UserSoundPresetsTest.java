package com.philco.dynbar.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Testes JVM puros do codec de presets de EQ salvos (PHILCOOS-EQ-02). */
public class UserSoundPresetsTest {

    @Test public void decodeNullEmptyAndGarbage() {
        assertTrue(UserSoundPresets.decode(null).isEmpty());
        assertTrue(UserSoundPresets.decode("").isEmpty());
        assertTrue(UserSoundPresets.decode(";;").isEmpty());
        assertTrue(UserSoundPresets.decode("sem pipes").isEmpty());
    }

    @Test public void roundTripKeepsAllValues() {
        List<UserSoundPresets.Preset> presets = new ArrayList<UserSoundPresets.Preset>();
        presets.add(new UserSoundPresets.Preset("user:1", "Meu EQ 1",
                new int[] {53, 49, 52, 58, 57, 54, 51}, 51, 52));
        presets.add(new UserSoundPresets.Preset("user:2", "Meu EQ 2",
                new int[] {0, 100, 50, 50, 50, 50, 50}, 0, 100));
        String raw = UserSoundPresets.encode(presets);
        List<UserSoundPresets.Preset> back = UserSoundPresets.decode(raw);
        assertEquals(2, back.size());
        assertEquals("user:1", back.get(0).id);
        assertEquals("Meu EQ 1", back.get(0).name);
        assertEquals(53, back.get(0).bands[0]);
        assertEquals(58, back.get(0).bands[3]);
        assertEquals(54, back.get(0).bands[5]);
        assertEquals(51, back.get(0).bass);
        assertEquals(52, back.get(0).treble);
        assertEquals(100, back.get(1).bands[1]);
        assertEquals(0, back.get(1).bass);
        assertEquals(100, back.get(1).treble);
    }

    @Test public void malformedSegmentsAreSkipped() {
        List<UserSoundPresets.Preset> back = UserSoundPresets.decode(
                "user:1|Meu EQ 1|1,2,3,4,5,6|50|50"          // 6 bandas
                        + ";user:2|Meu EQ 2|1,2,3,4,5,6,7|x|50" // bass não numérico
                        + ";user:3||1,2,3,4,5,6,7|50|50"        // nome vazio
                        + ";user:4|Meu EQ 4|1,2,3,4,5,6,7|50|50");
        assertEquals(1, back.size());
        assertEquals("user:4", back.get(0).id);
        assertEquals("Meu EQ 4", back.get(0).name);
    }

    @Test public void outOfRangeValuesAreClamped() {
        List<UserSoundPresets.Preset> back = UserSoundPresets.decode(
                "user:1|Meu EQ 1|-5,999,50,50,50,50,50|300|-9");
        assertEquals(1, back.size());
        assertEquals(0, back.get(0).bands[0]);
        assertEquals(100, back.get(0).bands[1]);
        assertEquals(100, back.get(0).bass);
        assertEquals(0, back.get(0).treble);
    }
}
