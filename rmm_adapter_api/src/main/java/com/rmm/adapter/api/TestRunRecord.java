package com.rmm.adapter.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * A test run of the tool: one test case in one test execution, with its
 * result; since contract 1.2.
 *
 * <p>Deliver the state the tool has now. Mirador compares the content itself:
 * a change after a terminal status becomes a new test run in Mirador, and the
 * former one stays as evidence.
 *
 * @param externalId      the stable identifier in the tool. It stays the same
 *                        when the tool executes the run again.
 * @param testExecutionId the {@link TestExecutionRecord#externalId()} it belongs to.
 * @param testCaseId      the identifier of the test case, as {@code readArtifacts} delivers it.
 * @param testCaseVersion the version of the test case the run was executed
 *                        against, as the tool names it; null if it has none.
 * @param url             address in the tool; null if there is none.
 * @param statusId        a {@link TestStatus#id()} of a run; required.
 * @param assignee        the person who is to execute it; null if there is none.
 * @param executedBy      the person who executed it; null if unknown.
 * @param startedAt       null if not started or unknown.
 * @param finishedAt      null if not finished or unknown.
 * @param updatedAt       last change in the tool; null if unknown.
 * @param comment         as HTML; null if there is none.
 * @param steps           the results of the steps in their order; for a parameterised
 *                        test case each step once per iteration.
 * @param iterations      the passes of a parameterised test case; empty without data sets.
 * @param defects         the defects of the run as a whole, without those of its steps.
 * @param evidence        the evidence of the run as a whole, without that of its steps.
 * @param values          everything else the tool states about the run, per field
 *                        name, as in {@link TestExecutionRecord#values()}.
 */
public record TestRunRecord(String externalId, String testExecutionId, String testCaseId,
                            String testCaseVersion, String url, String statusId, String assignee, String executedBy, Instant startedAt,
                            Instant finishedAt, Instant updatedAt, String comment, List<TestStepResult> steps,
                            List<TestIteration> iterations, List<TestDefect> defects, List<TestEvidence> evidence,
                            Map<String, List<String>> values) {

    public TestRunRecord {
        require("externalId", externalId);
        require("testExecutionId", testExecutionId);
        require("testCaseId", testCaseId);
        require("statusId", statusId);
        steps = steps == null ? List.of() : List.copyOf(steps);
        iterations = iterations == null ? List.of() : List.copyOf(iterations);
        defects = defects == null ? List.of() : List.copyOf(defects);
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        values = TestExecutionRecord.copyOf(values);
    }

    private static void require(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
    }
}
