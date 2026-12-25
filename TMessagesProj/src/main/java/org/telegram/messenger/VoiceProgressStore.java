package org.telegram.messenger;

import android.app.Activity;
import android.content.SharedPreferences;

/**
 * Remembers where the user stopped in every voice and round video message, so that each chat can be left and resumed
 * independently. An entry lives from the first second played until the message is played to its end.
 */
public class VoiceProgressStore {

    private static final String PREFERENCES = "voice_progress";
    /** From here on the message is ending: the last position before it stays saved until the player reports the end. */
    private static final float END = 0.999f;

    private VoiceProgressStore() {}

    /** View-once and self-destructing messages can't be resumed; previews, scheduled messages and the admin log aren't chats. */
    public static boolean isSupported(MessageObject message) {
        if (message == null || message.messageOwner == null || message.getId() == 0 || message.scheduled || message.eventId != 0) {
            return false;
        }
        if (!message.isVoice() && !message.isRoundVideo()) {
            return false;
        }
        return message.messageOwner.ttl <= 0 && (message.messageOwner.media == null || message.messageOwner.media.ttl_seconds == 0);
    }

    /** The saved position, 0 to 1; 0 when there is none. */
    public static float get(MessageObject message) {
        return isSupported(message) ? preferences().getFloat(key(message), 0) : 0;
    }

    public static void save(MessageObject message, float progress) {
        if (!isSupported(message) || Float.isNaN(progress) || progress >= END) {
            return;
        }
        if (progress <= 0) {
            clear(message);
        } else {
            preferences().edit().putFloat(key(message), progress).apply();
        }
    }

    public static void clear(MessageObject message) {
        if (isSupported(message) && preferences().contains(key(message))) {
            preferences().edit().remove(key(message)).apply();
        }
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFERENCES, Activity.MODE_PRIVATE);
    }

    /** Message ids repeat between accounts and between channels. */
    private static String key(MessageObject message) {
        return UserConfig.getInstance(message.currentAccount).getClientUserId() + "_" + message.getDialogId() + "_" + message.getId();
    }
}
