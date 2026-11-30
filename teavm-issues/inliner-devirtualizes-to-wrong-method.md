# The inliner's devirtualization calls the wrong method when a method returns an array it was given

**TeaVM:** 0.17.0 and master `7d182718c`. Full optimisation only. Under Wasm GC
the module fails to compile, or the call traps with `illegal cast`.

## Reproducer

```java
enum Colour { RED }

@Test
public void stringPassedThroughAMethodThatAlsoReturnsArrays() {
    Object converted = convert("12", 1);
    assertTrue(converted instanceof Text && ((Text) converted).value.equals("12"));
}

@Test
public void arrayPassedThroughTheSameMethod() {
    Colour[] colours = {Colour.RED};
    assertTrue(convert(colours, 0) == colours);
    assertTrue(colours[0].toString().equals("RED"));
}

private static Object convert(Object value, int mode) {
    String text = value.toString();
    if (mode == 1) {
        return new Text(text);
    }
    // three more branches like the first, so that convert is not inlined
    return value;
}

static final class Text {
    final String value;
    Text(String value) { this.value = value; }
}
```

**Expected:** both tests pass. **Actual under Wasm GC (optimised):** compiling
the test class fails with a `NullPointerException` in
`WasmGCMethodGenerator.generateRegularMethodBody`. With the first defect below
fixed, `arrayPassedThroughTheSameMethod` traps with `illegal cast` in `convert`.
JavaScript is not affected in this reproducer, because there the array item
types also include `StackTraceElement`, which leaves two implementations.

The checks avoid JUnit's `Object` parameters on purpose. Passing the results to
`assertEquals` or `assertSame` mixes in array item types from every other caller,
which hides the fault.

## Where the fault lies

The dependency analysis is correct: `value` has types `String` and `Colour[]`,
and `Devirtualization` keeps `toString()` virtual. The inliner runs
`ClassInference` again on the inlined program and gets it wrong in three places:

1. `GraphBuildingVisitor.visit(ExitInstruction)` steps to the result's array
   item before adding its types. So the result's item types (`Colour`) are added
   at degree 0 of the returned variable, instead of to its items. The same
   method's `writeValue` does this correctly.
2. `GraphBuildingVisitor` has no `visit(NullCheckInstruction)`, so the receiver
   of `nullCheck` gets none of the checked value's types. Here the receiver is
   the variable that both calls `toString()` and is returned. Its only type is
   therefore the stray `Colour`, and `Inlining.devirtualize` makes a direct call
   to `Enum.toString()`.
3. With 1 and 2 fixed, the receiver has types `String` and `Colour[]`, but
   `Inlining.devirtualize` skips every type that is not a `ValueType.Object`. The
   array drops out, `String.toString()` becomes the only implementation, and the
   array then fails the weak cast to `String`. `Devirtualization.implementations`
   resolves an array's methods on `java.lang.Object`; the inliner should do the
   same.

In sarto-config the effect was a direct `Enum.toString()` call on a `String`,
from `ConfigValues.convertNumber`, which returns `value` unchanged when it is not
a number.

## Proposed fix

In `ClassInference.GraphBuildingVisitor`:

```java
@Override
public void visit(ExitInstruction insn) {
    if (insn.getValueToReturn() != null) {
        writeValue(thisMethodDep.getResult(), insn.getValueToReturn());
    }
}

@Override
public void visit(NullCheckInstruction insn) {
    assignmentGraphBuilder.addEdge(insn.getValue().getIndex(), insn.getReceiver().getIndex());
}
```

In `Inlining.devirtualize`, treat a `ValueType.Array` as `java.lang.Object`
when resolving implementations, as `Devirtualization` does.
`instanto-teavm-core-patch` carries all three changes;
`ReturnedArrayDevirtualizationTeaVmTest` covers them.
