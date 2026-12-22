package com.rmm.remote.tck;

import tools.jackson.databind.JsonNode;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The rules for the pages of {@code /read/test-executions} and
 * {@code /read/test-runs} ({@code docs/REMOTE_PROTOCOL.md}, "Test executions
 * and test runs").
 */
final class TestPhaseChecks {

    static final Set<String> STATES = Set.of("PLANNED", "IN_PROGRESS", "CLOSED");
    static final Set<String> EFFECTS = Set.of("PASSED", "FAILED", "NOT_EXECUTED");
    static final Set<String> SCOPES = Set.of("RUN", "STEP", "BOTH");

    private TestPhaseChecks() {
    }

    /** A status list with known effects and scopes and no id twice within one scope. */
    private static JsonNode requireStatuses(JsonNode answer) {
        JsonNode statuses = answer.path("statuses");
        if (!statuses.isArray()) {
            throw new ServiceContractViolation("Case 6: /read/test-statuses answered no statuses array: " + answer);
        }
        Set<String> ids = new HashSet<>();
        for (JsonNode status : statuses) {
            requireOneOf(status, "effect", EFFECTS, "/read/test-statuses");
            requireOneOf(status, "scope", SCOPES, "/read/test-statuses");
            String id = text(status, "id", "/read/test-statuses");
            for (String scope : List.of("RUN", "STEP")) {
                if (covers(status, scope) && !ids.add(scope + " " + id)) {
                    throw new ServiceContractViolation("Case 6: /read/test-statuses names an id twice: " + statuses);
                }
            }
        }
        return statuses;
    }

    private static boolean covers(JsonNode status, String scope) {
        String own = status.path("scope").asString("");
        return own.isBlank() || own.equals("BOTH") || own.equals(scope);
    }

    /** The identifiers of the test executions, each with a known state. */
    static Set<String> requireExecutions(List<JsonNode> executions) {
        Set<String> ids = new HashSet<>();
        for (JsonNode execution : executions) {
            ids.add(text(execution, "externalId", "/read/test-executions"));
            text(execution, "state", "/read/test-executions");
            requireOneOf(execution, "state", STATES, "/read/test-executions");
        }
        return ids;
    }

    /** Every test run names a delivered test execution, a test case and a listed status. */
    static void requireRuns(List<JsonNode> runs, Set<String> executions, JsonNode statusAnswer) {
        JsonNode statuses = requireStatuses(statusAnswer);
        for (JsonNode run : runs) {
            String id = text(run, "externalId", "/read/test-runs");
            text(run, "testCaseId", "/read/test-runs");
            String execution = text(run, "testExecutionId", "/read/test-runs");
            if (!executions.contains(execution)) {
                throw new ServiceContractViolation("Case 6: /read/test-runs delivers <" + id + "> for the test"
                        + " execution <" + execution + ">, which /read/test-executions did not deliver");
            }
            requireListed(text(run, "statusId", "/read/test-runs"), "RUN", statuses, id);
            for (JsonNode step : run.path("steps")) {
                if (step.path("position").asInt(0) < 1) {
                    throw new ServiceContractViolation("Case 6: a step of <" + id + "> has no position from 1");
                }
                String status = step.path("statusId").asString("");
                if (!status.isBlank()) {
                    requireListed(status, "STEP", statuses, id);
                }
            }
        }
    }

    /** {@code elementIds} names test executions: all runs of the named one are delivered again. */
    static void requireRunsOf(String execution, List<JsonNode> runs, List<JsonNode> again) {
        Set<String> delivered = new HashSet<>();
        again.forEach(run -> delivered.add(run.path("externalId").asString("")));
        for (JsonNode run : runs) {
            if (execution.equals(run.path("testExecutionId").asString(""))
                    && !delivered.contains(run.path("externalId").asString(""))) {
                throw new ServiceContractViolation("Case 6: /read/test-runs with elementIds [" + execution
                        + "] delivered " + delivered + " — elementIds names test executions, whose runs are all"
                        + " delivered");
            }
        }
    }

    private static void requireListed(String status, String scope, JsonNode statuses, String run) {
        for (JsonNode listed : statuses) {
            if (covers(listed, scope) && status.equals(listed.path("id").asString(""))) {
                return;
            }
        }
        if (!statuses.isEmpty()) {
            throw new ServiceContractViolation("Case 6: /read/test-runs delivers <" + run + "> with the status <"
                    + status + ">, which /read/test-statuses does not name");
        }
    }

    private static String text(JsonNode node, String field, String path) {
        String value = node.path(field).asString("");
        if (value.isBlank()) {
            throw new ServiceContractViolation("Case 6: " + path + " delivers an element without <" + field + ">: "
                    + node);
        }
        return value;
    }

    private static void requireOneOf(JsonNode node, String field, Set<String> known, String path) {
        String value = node.path(field).asString("");
        if (!value.isBlank() && !known.contains(value)) {
            throw new ServiceContractViolation("Case 6: " + path + " delivers the " + field + " <" + value
                    + "> — one of " + known);
        }
    }
}
