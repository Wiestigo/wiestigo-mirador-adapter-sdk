package com.rmm.adapter.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One pass of a parameterised test case over its data sets; since contract 1.2.
 *
 * @param number     from 1; {@link TestStepResult#iteration()} names it.
 * @param statusId   a {@link TestStatus#id()} of a run; null if the tool states none.
 * @param parameters the values of this pass, per parameter name.
 */
public record TestIteration(int number, String statusId, Map<String, String> parameters) {

    public TestIteration {
        if (number < 1) {
            throw new IllegalArgumentException("number counts from 1");
        }
        parameters = parameters == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
    }
}
