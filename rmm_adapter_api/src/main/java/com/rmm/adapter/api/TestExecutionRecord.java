package com.rmm.adapter.api;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;

/**
 * A test execution of the tool: the frame of its test runs with their common
 * context; since contract 1.2. In Mirador it becomes a copy, the tool keeps
 * the original.
 *
 * @param externalId   the stable identifier in the tool.
 * @param key          the key that people read; null if the tool has none.
 * @param name         the title.
 * @param description  as HTML; null if there is none.
 * @param url          address in the tool; null if there is none.
 * @param testPlanIds  the identifiers of the test plans it belongs to, as
 *                     {@code readArtifacts} delivers them.
 * @param environments the test environments by name.
 * @param state        how far it is; required.
 * @param closedAt     when it reached {@link State#CLOSED}; null if unknown or not closed.
 * @param updatedAt    last change in the tool; null if unknown.
 * @param assignee     the person responsible; null if there is none.
 * @param values       everything else the tool states about it, per field name
 *                     (labels, fix versions, custom fields), as display values.
 *                     The administrator chooses in Mirador from which of them
 *                     variant and product version are read; the adapter
 *                     interprets none. A name is unique and stays the same
 *                     from run to run, because a missing value there counts as
 *                     a change: make a name that the tool has twice unique
 *                     (for example with the field's identifier), and deliver a
 *                     field that is empty as an empty list.
 */
public record TestExecutionRecord(String externalId, String key, String name, String description, String url,
                                  List<String> testPlanIds, List<String> environments, State state,
                                  Instant closedAt, Instant updatedAt, String assignee,
                                  Map<String, List<String>> values) {

    /** The state of a test execution, independent of the workflow of the tool. */
    public enum State { PLANNED, IN_PROGRESS, CLOSED }

    public TestExecutionRecord {
        if (externalId == null || externalId.isBlank()) {
            throw new IllegalArgumentException("externalId must not be empty");
        }
        if (state == null) {
            throw new IllegalArgumentException("state must not be null");
        }
        name = name == null || name.isBlank() ? (key == null || key.isBlank() ? externalId : key) : name;
        testPlanIds = testPlanIds == null ? List.of() : List.copyOf(testPlanIds);
        environments = environments == null ? List.of() : List.copyOf(environments);
        values = copyOf(values);
    }

    static Map<String, List<String>> copyOf(Map<String, List<String>> values) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        if (values != null) {
            values.forEach((field, content) -> copy.put(field, content == null ? List.of() : List.copyOf(content)));
        }
        return Collections.unmodifiableMap(copy);
    }
}
