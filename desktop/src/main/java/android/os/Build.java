package android.os;

/** Desktop stand-in for the one field the runtime reads: no Android version (paths for old Android are taken). */
public final class Build {
    private Build() {}

    public static final class VERSION {
        private VERSION() {}

        public static final int SDK_INT = 0;
    }
}
