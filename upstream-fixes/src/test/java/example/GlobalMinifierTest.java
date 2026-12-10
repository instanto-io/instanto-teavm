package example;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.jso.JSBody;
import org.teavm.junit.*;

@RunWith(TeaVMTestRunner.class)
@SkipJVM
@OnlyPlatform(TestPlatform.JAVASCRIPT)
@EachTestCompiledSeparately
public class GlobalMinifierTest {
    @Test @AttachJavaScript("globals.js") public void lexicalRead() { assertEquals(49, read(42)); }
    @Test @AttachJavaScript("globals.js") public void inlineLexicalRead() { int value = input(); assertEquals(42, value); assertEquals(49, inlineRead(value)); }
    @Test @AttachJavaScript("globals.js") public void lexicalWrite() { assertEquals(49, write(42)); assertEquals(42, lexicalB()); }
    @Test @AttachJavaScript("globals.js") public void inlineLexicalWrite() { assertEquals(49, inlineWrite(42)); assertEquals(42, lexicalB()); }
    @Test @AttachJavaScript("globals.js") public void lexicalUpdate() { assertEquals(49, update(42)); assertEquals(8, lexicalB()); }
    @Test @AttachJavaScript("globals.js") public void nestedClosure() { assertEquals(49, closure(42)); }
    @Test @AttachJavaScript("globals.js") public void lexicalAndLocalShadow() { assertEquals(52, localShadow(42)); }
    @Test @AttachJavaScript("globals.js") public void lexicalFunctionReceiver() { assertEquals(49, call(42, 0)); }
    @Test @AttachJavaScript("globals.js") public void inlineFunctionReceiver() { assertEquals(49, inlineCall(42, 0)); }
    @Test @AttachJavaScript("globals.js") public void lexicalObject() { assertEquals(49, object(42, 0, 0)); }
    @Test @AttachJavaScript("globals.js") public void missingGlobalTypeof() { assertEquals(49, missing(42, 0, 0, 0)); }
    @Test @AttachJavaScript("globals.js") public void inlineMissingGlobalTypeof() { assertEquals(49, inlineMissing(42, 0, 0, 0)); }
    @Test @AttachJavaScript("globals.js") public void unminifiedParameterName() { assertEquals(49, plainName(42)); }
    @Test @AttachJavaScript("globals.js") public void unminifiedInlineParameterName() { assertEquals(49, inlinePlainName(42)); }
    @Test @AsyncEnabled @AttachJavaScript("globals.js") public void asyncCaller() throws InterruptedException {
        Thread.sleep(1);
        assertEquals(49, inlineRead(42));
    }

    @JSBody(script = "var result = 42; return result;")
    private static native int input();

    @JSBody(script = "return globalThis.readLexicalB();")
    private static native int lexicalB();

    @JSBody(params = "value", script = "var offset = b; return value + offset;")
    private static native int read(int value);
    @JSBody(params = "value", script = "return value + b;")
    private static native int inlineRead(int value);
    @JSBody(params = "value", script = "b = value; return b + 7;")
    private static native int write(int value);
    @JSBody(params = "value", script = "return (b = value) + 7;")
    private static native int inlineWrite(int value);
    @JSBody(params = "value", script = "var old = b++; return value + old;")
    private static native int update(int value);
    @JSBody(params = "value", script = "function read() { return value + b; } return read();")
    private static native int closure(int value);
    @JSBody(params = "value", script = "function read(b) { return b; } return value + b + read(3);")
    private static native int localShadow(int value);
    @JSBody(params = {"value", "unused"}, script = "var result = c(value); return result;")
    private static native int call(int value, int unused);
    @JSBody(params = {"value", "unused"}, script = "return c(value);")
    private static native int inlineCall(int value, int unused);
    @JSBody(params = {"value", "unused", "unused2"}, script = "var result = d.value; return value + result;")
    private static native int object(int value, int unused, int unused2);
    @JSBody(params = {"value", "unused", "unused2", "unused3"}, script = "var missing = typeof e === 'undefined'; return value + (missing ? 7 : 0);")
    private static native int missing(int value, int unused, int unused2, int unused3);
    @JSBody(params = {"value", "unused", "unused2", "unused3"}, script = "return value + (typeof e === 'undefined' ? 7 : 0);")
    private static native int inlineMissing(int value, int unused, int unused2, int unused3);
    @JSBody(params = "value", script = "var offset = var$1; return value + offset;")
    private static native int plainName(int value);
    @JSBody(params = "value", script = "return value + var$1;")
    private static native int inlinePlainName(int value);
}
