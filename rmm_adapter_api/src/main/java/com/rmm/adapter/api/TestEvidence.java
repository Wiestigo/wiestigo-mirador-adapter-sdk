package com.rmm.adapter.api;

/**
 * Evidence of a test run or a step: a reference, never the bytes; since
 * contract 1.2. The file stays in the tool.
 *
 * @param name file name or title.
 * @param url  address in the tool, or null.
 */
public record TestEvidence(String name, String url) {

    public TestEvidence {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be empty");
        }
        url = url == null || url.isBlank() ? null : url;
    }
}
