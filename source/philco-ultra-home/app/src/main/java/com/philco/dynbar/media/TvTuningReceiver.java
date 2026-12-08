package com.philco.dynbar.media;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Hidden, shell-only entry point for reversible one-shot Realtek picture/audio tuning. */
public final class TvTuningReceiver extends BroadcastReceiver {
    public static final String ACTION_INSPECT = "com.philco.dynbar.action.TV_TUNING_INSPECT";
    public static final String ACTION_APPLY = "com.philco.dynbar.action.TV_TUNING_APPLY";
    public static final String ACTION_RESTORE = "com.philco.dynbar.action.TV_TUNING_RESTORE";
    public static final String ACTION_APPLY_SOUND = "com.philco.dynbar.action.TV_TUNING_APPLY_SOUND";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (ACTION_INSPECT.equals(action)) {
            TvTuningProfile.inspect(context);
            TvTuningProfile.inspectSoundApi(context);
        } else if (ACTION_APPLY.equals(action)) TvTuningProfile.apply(context);
        else if (ACTION_RESTORE.equals(action)) TvTuningProfile.restore(context);
        else if (ACTION_APPLY_SOUND.equals(action)) {
            String current = TvTuningProfile.currentSoundPreset(context);
            TvTuningProfile.applySound(context,
                    current == null ? TvTuningProfile.SOUND_PRESET_MOVIE : current);
        }
    }
}
