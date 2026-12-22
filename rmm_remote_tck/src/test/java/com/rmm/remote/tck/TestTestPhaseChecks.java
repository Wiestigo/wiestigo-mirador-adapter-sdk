package com.rmm.remote.tck;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the checks of case 6 with answers that break one rule each. */
class TestTestPhaseChecks {

    private static final String RUN = "{'externalId':'R','testExecutionId':'E','testCaseId':'T','statusId':'PASS',"
            + "'steps':[{'position':1,'statusId':'PASS'}]}";

    private static JsonNode json(String text) {
        return JsonMapper.shared().readTree(text.replace('\'', '"'));
    }

    private static void violates(String expected, Runnable check) {
        String message = assertThrows(ServiceContractViolation.class, check::run).getMessage();
        assertTrue(message.contains(expected), message);
    }

    private static void runs(String run, String statuses) {
        TestPhaseChecks.requireRuns(List.of(json(run)), Set.of("E"), json("{'statuses':[" + statuses + "]}"));
    }

    @Test
    void answersThatKeepTheRulesPass() {
        assertEquals(Set.of("E"), TestPhaseChecks.requireExecutions(
                List.of(json("{'externalId':'E','state':'CLOSED'}"))));
        runs(RUN, "{'id':'PASS'}");
        runs(RUN, "{'id':'PASS','scope':'RUN'},{'id':'PASS','scope':'STEP'}");
        runs(RUN, "");
        TestPhaseChecks.requireRunsOf("E", List.of(json(RUN)), List.of(json(RUN)));
    }

    @Test
    void everyBrokenRuleIsReported() {
        violates("no statuses array", () -> TestPhaseChecks.requireRuns(List.of(), Set.of(), json("{}")));
        violates("twice", () -> runs(RUN, "{'id':'PASS'},{'id':'PASS','scope':'STEP'}"));
        violates("effect", () -> runs(RUN, "{'id':'PASS','effect':'OK'}"));
        violates("scope", () -> runs(RUN, "{'id':'PASS','scope':'ALL'}"));
        violates("<state>", () -> TestPhaseChecks.requireExecutions(List.of(json("{'externalId':'E'}"))));
        violates("<Done>", () -> TestPhaseChecks.requireExecutions(
                List.of(json("{'externalId':'E','state':'Done'}"))));
        violates("<X>", () -> runs(RUN.replace("'E'", "'X'"), ""));
        violates("does not name", () -> runs(RUN, "{'id':'FAIL'}"));
        violates("does not name", () -> runs(RUN, "{'id':'PASS','scope':'STEP'}"));
        violates("<testCaseId>", () -> runs(RUN.replace("'T'", "''"), ""));
        violates("position", () -> runs(RUN.replace("'position':1", "'position':0"), ""));
        violates("elementIds", () -> TestPhaseChecks.requireRunsOf("E", List.of(json(RUN)), List.of()));
    }

    /** A test execution the service could not read is known: its runs may still be delivered. */
    @Test
    void failuresOfAReadAreKept() {
        PagedRead read = new PagedRead("/read/test-executions", "Case 6");
        read.add(json("{'elements':[],'failures':[{'externalId':'E','message':'x'}],'readCount':1,'lastPage':true}"));
        assertEquals(Set.of("E"), read.failedIds());
    }
}
