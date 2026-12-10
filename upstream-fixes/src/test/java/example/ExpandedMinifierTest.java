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
public class ExpandedMinifierTest {
    @Test public void numericVar() { assertEquals(49, numericVarBody(42)); }
    @JSBody(params = "value", script = "var b = 7; return value + b;")
    private static native int numericVarBody(int value);
    @Test public void numericLet() { assertEquals(49, numericLetBody(42)); }
    @JSBody(params = "value", script = "let b = 7; return value + b;")
    private static native int numericLetBody(int value);
    @Test public void numericConst() { assertEquals(49, numericConstBody(42)); }
    @JSBody(params = "value", script = "const b = 7; return value + b;")
    private static native int numericConstBody(int value);
    @Test public void numericFunction() { assertEquals(49, numericFunctionBody(42)); }
    @JSBody(params = "value", script = "function b() { return 7; } return value + b();")
    private static native int numericFunctionBody(int value);
    @Test public void nestedParameter() { assertEquals(49, nestedParameterBody(42)); }
    @JSBody(params = "value", script = "function read(b) { return value + b; } return read(7);")
    private static native int nestedParameterBody(int value);
    @Test public void nestedVar() { assertEquals(49, nestedVarBody(42)); }
    @JSBody(params = "value", script = "function read() { var b = 7; return value + b; } return read();")
    private static native int nestedVarBody(int value);
    @Test public void nestedFunctionName() { assertEquals(49, nestedFunctionNameBody(42)); }
    @JSBody(params = "value", script = "return (function b() { return value + 7; })();")
    private static native int nestedFunctionNameBody(int value);
    @Test public void nestedClosures() { assertEquals(49, nestedClosuresBody(42)); }
    @JSBody(params = "value", script = "function outer(b) { return function(c) { return value + b + c; }; } return outer(3)(4);")
    private static native int nestedClosuresBody(int value);
    @Test public void blockLet() { assertEquals(49, blockLetBody(42)); }
    @JSBody(params = "value", script = "{ let b = 7; return value + b; }")
    private static native int blockLetBody(int value);
    @Test public void blockConst() { assertEquals(49, blockConstBody(42)); }
    @JSBody(params = "value", script = "{ const b = 7; return value + b; }")
    private static native int blockConstBody(int value);
    @Test public void catchBinding() { assertEquals(49, catchBindingBody(42)); }
    @JSBody(params = "value", script = "try { throw 7; } catch (b) { return value + b; }")
    private static native int catchBindingBody(int value);
    @Test public void finallyBlock() { assertEquals(42, finallyBlockBody(42)); }
    @JSBody(params = "value", script = "try { return value; } finally { let b = 7; value += b; }")
    private static native int finallyBlockBody(int value);
    @Test public void forLet() { assertEquals(33, forLetBody(10)); }
    @JSBody(params = "value", script = "var sum = 0; for (let b = 0; b < 3; ++b) { sum += value + b; } return sum;")
    private static native int forLetBody(int value);
    @Test public void forVar() { assertEquals(33, forVarBody(10)); }
    @JSBody(params = "value", script = "var sum = 0; for (var b = 0; b < 3; ++b) { sum += value + b; } return sum;")
    private static native int forVarBody(int value);
    @Test public void switchBlock() { assertEquals(49, switchBlockBody(42)); }
    @JSBody(params = "value", script = "switch (value) { case 42: { let b = 7; return value + b; } default: return 0; }")
    private static native int switchBlockBody(int value);
    @Test public void multipleParameters() { assertEquals(49, multipleParametersBody(20, 22)); }
    @JSBody(params = {"left", "right"}, script = "var b = 3; var c = 4; return left + right + b + c;")
    private static native int multipleParametersBody(int left, int right);
    @Test public void multipleLexicalParameters() { assertEquals(49, multipleLexicalParametersBody(20, 22)); }
    @JSBody(params = {"left", "right"}, script = "let b = 3; const c = 4; return left + right + b + c;")
    private static native int multipleLexicalParametersBody(int left, int right);
    @Test public void aliasPrefixCollision() { assertEquals(56, aliasPrefixCollisionBody(42)); }
    @JSBody(params = "value", script = "var $jsbody$0 = 3; var $jsbody$1 = 4; var b = 7; return value + $jsbody$0 + $jsbody$1 + b;")
    private static native int aliasPrefixCollisionBody(int value);
    @Test public void parameterMutation() { assertEquals(49, parameterMutationBody(42)); }
    @JSBody(params = "value", script = "var b = 7; value += b; return value;")
    private static native int parameterMutationBody(int value);
    @Test public void propertyName() { assertEquals(49, propertyNameBody(42)); }
    @JSBody(params = "value", script = "var obj = {b: 7}; return value + obj.b;")
    private static native int propertyNameBody(int value);
    @Test public void unrelatedNames() { assertEquals(49, unrelatedNamesBody(42)); }
    @JSBody(params = "value", script = "var amount = 7; return value + amount;")
    private static native int unrelatedNamesBody(int value);
    @Test public void inlineControl() { assertEquals(49, inlineControlBody(42)); }
    @JSBody(params = "value", script = "return value + 7;")
    private static native int inlineControlBody(int value);
    @Test public void sameOriginalVar() { assertEquals(14, sameOriginalVarBody(42)); }
    @JSBody(params = "b", script = "var b = 7; return b + b;")
    private static native int sameOriginalVarBody(int b);
    @Test public void intentionalNestedShadow() { assertEquals(49, intentionalNestedShadowBody(42)); }
    @JSBody(params = "value", script = "function read(value) { return value; } return read(7) + value;")
    private static native int intentionalNestedShadowBody(int value);
    @Test public void sameOriginalNestedShadow() { assertEquals(49, sameOriginalNestedShadowBody(42)); }
    @JSBody(params = "b", script = "function read(b) { return b; } return read(7) + b;")
    private static native int sameOriginalNestedShadowBody(int b);
    @Test public void hoistedFunction() { assertEquals(49, hoistedFunctionBody(42)); }
    @JSBody(params = "value", script = "return value + b(); function b() { return 7; }")
    private static native int hoistedFunctionBody(int value);
    @Test public void hoistedVar() { assertEquals(49, hoistedVarBody(42)); }
    @JSBody(params = "value", script = "var result = value; var b = 7; return result + b;")
    private static native int hoistedVarBody(int value);
    @Test public void instanceReceiver() { assertEquals(49, Box.create().read()); }
    @Test public void instanceReceiverAndArgument() { assertEquals(56, Box.create().add(7)); }
    abstract static class Box implements JSObject {
        @JSBody(script = "return { value: 42 };")
        static native Box create();
        @JSBody(script = "var b = 7; return this.value + b;")
        native int read();
        @JSBody(params = "amount", script = "var b = 3; var c = 4; return this.value + amount + b + c;")
        native int add(int amount);
    }
}
