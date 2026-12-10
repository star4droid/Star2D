package com.star4droid.star2d.remote;

/** Public door to {@link GameTools#spokenState()} for the TalkBack help bubble. */
public final class GameSpeech {
    private GameSpeech() {}

    /** The running game in words, or null when no game is running. Call from a worker thread. */
    public static String state() throws Exception {
        return GameTools.spokenState();
    }
}
