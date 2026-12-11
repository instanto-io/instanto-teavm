package example;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.junit.*;
@RunWith(TeaVMTestRunner.class)
@SkipJVM
@OnlyPlatform(TestPlatform.JAVASCRIPT)
@EachTestCompiledSeparately
public class GlobalNameCollisionTest {
    @Test public void globalNameRemainsVisible() {
        install();
        try { assertEquals(49, addGlobal(42)); } finally { restore(); }
    }
    @JSBody(script = "globalThis.__minifierSavedB = Object.getOwnPropertyDescriptor(globalThis, 'b'); globalThis.b = 7;")
    private static native void install();
    @JSBody(script = "if (globalThis.__minifierSavedB) { Object.defineProperty(globalThis, 'b', globalThis.__minifierSavedB); } else { delete globalThis.b; } delete globalThis.__minifierSavedB;")
    private static native void restore();
    @JSBody(params = "value", script = "var offset = b; return value + offset;")
    private static native int addGlobal(int value);
}
