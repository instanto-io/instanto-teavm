# A catch handler that throws escapes the enclosing try in optimised JavaScript

**TeaVM:** 0.17.0 and master `2d924d9` (2026-11-27). JavaScript at full
optimisation only; Wasm GC and unoptimised JavaScript are correct. 0.16.0 fails
other shapes of the same code.

## Reproducer

```java
@Test
public void handlerThatReturnsAfterThrowing() {
    assertEquals(500, returnsFromEachBranch());
}

private static void fail() {
    Integer.parseInt("invalid input");
}

private static int returnsFromEachBranch() {
    try {
        try {
            fail();
            return 200;
        } catch (NumberFormatException inner) {
            fail();
            return 400;
        }
    } catch (Exception outer) {
        return 500;
    }
}
```

**Expected:** 500. **Actual:** the second `NumberFormatException` reaches the
test.

## Where the fault lies

The optimised program is correct: the inner handler's block keeps its own
`catch java.lang.Exception` edge after every optimisation. `StatementRenderer`
then writes a try statement whose only content is another try as one JavaScript
`try` with a single `catch` that tests each exception type in turn. That moves the
inner handler out of the outer try, so an exception it throws is not caught.

## Proposed fix

Write nested try statements as one only when the inner handler cannot throw, for
example when it only assigns constants or variables, breaks or continues.
Otherwise keep the inner try nested in the outer one. `instanto-teavm-core-patch`
does this; `NestedTryTeaVmTest` covers it.
