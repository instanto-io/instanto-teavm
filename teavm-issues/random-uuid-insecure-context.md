# UUID.randomUUID() throws on pages that are not secure contexts

**TeaVM version:** 0.17.0, and master as of 2026-11-29 (`736bc31b1`).

## Summary

`TUUID.randomUUID()` calls `crypto.randomUUID()` when `Crypto.isSupported()`,
which only checks `crypto != null`. Browsers define `crypto` everywhere but
`crypto.randomUUID` only in secure contexts (HTTPS, or localhost). On a page
served over plain HTTP from any other address, such as a LAN or VPN address,
`randomUUID()` throws `TypeError: crypto.randomUUID is not a function` instead
of using the fallback that follows it.

## Reproducer

Removing `crypto.randomUUID` gives a secure page the same `crypto` object as an
insecure one:

```java
@RunWith(TeaVMTestRunner.class)
public class RandomUuidTest {
    @Test
    @SkipJVM
    public void givesAUuidOnAPageWithoutCryptoRandomUuid() {
        hideRandomUuid();
        try {
            UUID.randomUUID();
        } finally {
            restoreRandomUuid();
        }
    }

    @JSBody(script = "crypto.randomUUID = undefined;")
    private static native void hideRandomUuid();

    @JSBody(script = "delete crypto.randomUUID;")
    private static native void restoreRandomUuid();
}
```

## Where the fault lies

`org.teavm.classlib.java.util.TUUID.randomUUID()` and
`org.teavm.jso.crypto.Crypto.isSupported()`.

## Proposed fix

Check for the function that is called, not only for the object:

```java
@JSBody(script = "return typeof crypto !== 'undefined' && crypto !== null"
        + " && typeof crypto.randomUUID === 'function';")
private static native boolean hasRandomUuid();
```

`Crypto.isSupported()` is public API and other callers may use `getRandomValues`,
which insecure pages do have, so the check belongs in `TUUID`.

## Our workaround

`instanto-teavm-classlib` replaces the body of `UUID.randomUUID()` with
`RandomUuids.random()`, which makes that check and otherwise uses TeaVM's own
fallback.
