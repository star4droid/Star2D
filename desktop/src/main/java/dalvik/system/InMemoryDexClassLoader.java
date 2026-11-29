package dalvik.system;

import java.nio.ByteBuffer;

/**
 * Desktop stand-in: never used there (StageImp takes it only when Build.VERSION.SDK_INT >= 26, which is 0 on desktop);
 * present so the shared runtime sources compile.
 */
public class InMemoryDexClassLoader extends ClassLoader {
    public InMemoryDexClassLoader(ByteBuffer dex, ClassLoader parent) {
        super(parent);
    }
}
