package com.rmm.adapter.api;

import java.util.List;

/**
 * The result of one step of a test run; since contract 1.2.
 *
 * <p>Mirador finds the step of the test case by {@code stepId}, without one by
 * {@code position}. The test case may have changed since the run: deliver
 * {@code actionHtml}, {@code dataHtml} and {@code expectedHtml} as they were
 * executed if the tool keeps them, so that Mirador can see that a step no
 * longer is the one tested.
 *
 * @param position     the position of the step in the test case, from 1.
 * @param iteration    the {@link TestIteration#number()}; null if the test case
 *                     has no data sets.
 * @param stepId       the identifier of the step in the <em>test case</em>, as
 *                     {@code readArtifacts} delivers it; null if the tool names
 *                     only the step of the run.
 * @param statusId     a {@link TestStatus#id()} of a step; null if the step has no status.
 * @param actionHtml   the action as executed; null if unknown.
 * @param dataHtml     the test data as executed; null if unknown or none.
 * @param expectedHtml the expected result as executed; null if unknown or none.
 * @param actualHtml   the actual result; null if there is none.
 * @param commentHtml  the comment on the step; null if there is none.
 * @param defects      the defects attached to this step.
 * @param evidence     the evidence attached to this step.
 */
public record TestStepResult(int position, Integer iteration, String stepId, String statusId, String actionHtml,
                             String dataHtml, String expectedHtml, String actualHtml, String commentHtml,
                             List<TestDefect> defects, List<TestEvidence> evidence) {

    public TestStepResult {
        if (position < 1) {
            throw new IllegalArgumentException("position counts from 1");
        }
        if (iteration != null && iteration < 1) {
            throw new IllegalArgumentException("iteration counts from 1");
        }
        defects = defects == null ? List.of() : List.copyOf(defects);
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
    }
}
