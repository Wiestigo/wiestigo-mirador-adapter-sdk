package com.rmm.adapter.api;

/**
 * A status that a test run (or a step of it) can have in the tool; since
 * contract 1.2. Tools let their administrators define statuses, so Mirador
 * reads the list instead of assuming one ({@link SourceReader#readTestStatuses}).
 *
 * @param id       the identifier that {@link TestRunRecord#statusId()} and
 *                 {@link TestStepResult#statusId()} name.
 * @param name     the display name; the identifier if the tool has none.
 * @param terminal whether a test run with this status is finished; null if the
 *                 tool does not say. The administrator then decides it in Mirador.
 * @param effect   what the status means for the coverage of a requirement;
 *                 null if the tool does not say.
 * @param color    colour as {@code #rrggbb}, or null.
 * @param scope    where the status occurs; null counts as {@link Scope#BOTH}. An
 *                 id is unique within runs and within steps: a tool that keeps
 *                 two lists delivers each with its scope, and both may name
 *                 the same id.
 */
public record TestStatus(String id, String name, Boolean terminal, Effect effect, String color, Scope scope) {

    /** Whether a status belongs to test runs, to their steps, or to both. */
    public enum Scope { RUN, STEP, BOTH }

    /** The meaning of a status for the coverage. */
    public enum Effect { PASSED, FAILED, NOT_EXECUTED }

    public TestStatus {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be empty");
        }
        name = name == null || name.isBlank() ? id : name;
        scope = scope == null ? Scope.BOTH : scope;
        if (color != null && !color.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("color must have the form #rrggbb");
        }
    }
}
