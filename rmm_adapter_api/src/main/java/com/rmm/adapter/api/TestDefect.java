package com.rmm.adapter.api;

/**
 * A defect that a test run names; since contract 1.2. A tool names it by
 * identifier, by key, or by both; at least one is present.
 *
 * @param externalId the identifier under which {@code readArtifacts} would
 *                   deliver the defect, or null if the tool states only the key.
 * @param key        the key that people read ({@code PROJ-12}), or null.
 */
public record TestDefect(String externalId, String key) {

    public TestDefect {
        externalId = externalId == null || externalId.isBlank() ? null : externalId;
        key = key == null || key.isBlank() ? null : key;
        if (externalId == null && key == null) {
            throw new IllegalArgumentException("A defect needs externalId or key");
        }
    }
}
