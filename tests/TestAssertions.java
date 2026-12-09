import java.util.Objects;

public class TestAssertions {
    public static void assertEquals(double expected, double actual, double delta, String message) {
        if (Double.isNaN(actual) || Math.abs(expected - actual) > delta) {
            throw new AssertionError(message + " | expected: " + expected + " (?" + delta + "), actual: " + actual);
        }
    }

    public static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + " | expected: " + expected + ", actual: " + actual);
        }
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message + " | expected: true, actual: false");
        }
    }

    public static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message + " | expected: false, actual: true");
        }
    }

    public static void assertNull(Object actual, String message) {
        if (actual != null) {
            throw new AssertionError(message + " | expected: null, actual: " + actual);
        }
    }

    public static void assertNotNull(Object actual, String message) {
        if (actual == null) {
            throw new AssertionError(message + " | expected: non-null, actual: null");
        }
    }

    public static void assertThrows(Class<? extends Throwable> expectedType, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expectedType.isInstance(t)) {
                return;
            }
            throw new AssertionError(message + " | expected exception: " + expectedType.getSimpleName()
                + ", actual: " + t.getClass().getSimpleName());
        }
        throw new AssertionError(message + " | expected exception: " + expectedType.getSimpleName()
            + ", but nothing was thrown");
    }
}
