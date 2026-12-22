package com.rmm.adapter.tck;

import com.rmm.adapter.api.AdapterCapabilities;
import com.rmm.adapter.api.AdapterException;
import com.rmm.adapter.api.ReadScope;
import com.rmm.adapter.api.SourcePage;
import com.rmm.adapter.api.SourceReader;
import com.rmm.adapter.api.SyncPhase;
import com.rmm.adapter.api.SyncRunContext;
import com.rmm.adapter.api.TestExecutionRecord;
import com.rmm.adapter.api.TestIteration;
import com.rmm.adapter.api.TestRunRecord;
import com.rmm.adapter.api.TestStatus;
import com.rmm.adapter.api.TestStepResult;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** The rules of the read phases for test executions and test runs (contract 1.2). */
final class TestPhases {

    private TestPhases() {
    }

    static void check(ReadContract.Paging paging, SourceReader reader, AdapterCapabilities capabilities,
                      SyncRunContext run, int maxPages) throws AdapterException {
        if (!capabilities.reads(SyncPhase.TEST_EXECUTIONS)) {
            return;
        }
        boolean withRuns = capabilities.reads(SyncPhase.TEST_RUNS);
        List<TestStatus> statuses = withRuns ? statusesOf(reader, run) : List.of();
        ReadContract.PhaseResult<TestExecutionRecord> executions = ReadContract.readAll(paging, "readTestExecutions",
                reader::readTestExecutions, run, ReadScope.full(), maxPages);
        Set<String> executionIds = executions.elements().stream().map(TestExecutionRecord::externalId)
                .collect(Collectors.toCollection(HashSet::new));
        if (!executionIds.isEmpty()) {
            String named = executions.elements().get(0).externalId();
            List<String> delivered = ReadContract.readAll(paging, "readTestExecutions(ids)",
                            reader::readTestExecutions, run, ReadScope.ofIds(List.of(named)), maxPages).elements()
                    .stream().map(TestExecutionRecord::externalId).toList();
            if (!delivered.equals(List.of(named))) {
                throw new TckViolation("readTestExecutions with ReadScope.ofIds(<" + named + ">) delivered "
                        + delivered + ", expected exactly this test execution");
            }
        }
        requireListed("readTestExecutions", SyncPhase.TEST_EXECUTIONS, reader, run, executionIds);
        executions.failures().forEach(failure -> executionIds.add(failure.externalId()));
        if (withRuns) {
            checkRuns(paging, reader, run, maxPages, statuses, executionIds);
        }
        if (capabilities.supportsDeltaRead()) {
            ReadScope lastDay = ReadScope.since(Instant.now().minus(Duration.ofDays(1)));
            ReadContract.readAll(paging, "readTestExecutions(delta)", reader::readTestExecutions, run, lastDay,
                    maxPages);
            if (withRuns) {
                ReadContract.readAll(paging, "readTestRuns(delta)", reader::readTestRuns, run, lastDay, maxPages);
            }
        }
    }

    /** What the reader delivers exists: a list that omits it would have the host delete it. */
    static void requireListed(String method, SyncPhase phase, SourceReader reader, SyncRunContext run,
                              Set<String> delivered) throws AdapterException {
        Set<String> listed = reader.readExistingIds(run, phase).orElse(null);
        if (listed != null && !listed.containsAll(delivered)) {
            Set<String> omitted = new HashSet<>(delivered);
            omitted.removeAll(listed);
            throw new TckViolation("readExistingIds(" + phase + ") omits " + omitted + ", which " + method
                    + " delivers — the host would delete them");
        }
    }

    static List<TestStatus> statusesOf(SourceReader reader, SyncRunContext run) throws AdapterException {
        List<TestStatus> statuses = reader.readTestStatuses(run);
        if (statuses == null) {
            throw new TckViolation("readTestStatuses returned null — return List.of() if the tool states none");
        }
        for (TestStatus.Scope other : List.of(TestStatus.Scope.STEP, TestStatus.Scope.RUN)) {
            List<String> ids = statuses.stream().filter(status -> status.scope() != other).map(TestStatus::id).toList();
            if (new HashSet<>(ids).size() < ids.size()) {
                throw new TckViolation("readTestStatuses names an id twice within one scope: " + ids);
            }
        }
        return statuses;
    }

    private static void checkRuns(ReadContract.Paging paging, SourceReader reader, SyncRunContext run, int maxPages,
                                  List<TestStatus> statuses, Set<String> executionIds) throws AdapterException {
        Set<String> complete = ConcurrentHashMap.newKeySet();
        ReadContract.PhaseResult<TestRunRecord> read = ReadContract.readAll(paging, "readTestRuns",
                (context, scope, cursor) -> noting(complete, reader.readTestRuns(context, scope, cursor)), run,
                ReadScope.full(), maxPages);
        List<TestRunRecord> runs = read.elements();
        for (String id : complete) {
            if (!executionIds.contains(id)) {
                throw new TckViolation("readTestRuns names <" + id + "> in completeParentIds, which is no delivered"
                        + " test execution — completeParentIds names test executions, not test runs");
            }
        }
        for (TestRunRecord testRun : runs) {
            if (!executionIds.contains(testRun.testExecutionId())) {
                throw new TckViolation("readTestRuns delivers <" + testRun.externalId() + "> for the test execution <"
                        + testRun.testExecutionId() + ">, which readTestExecutions did not deliver");
            }
            requireKnown(statuses, TestStatus.Scope.RUN, testRun.statusId(), testRun);
            for (TestIteration iteration : testRun.iterations()) {
                requireKnown(statuses, TestStatus.Scope.RUN, iteration.statusId(), testRun);
            }
            for (TestStepResult step : testRun.steps()) {
                requireKnown(statuses, TestStatus.Scope.STEP, step.statusId(), testRun);
                if (step.iteration() != null && testRun.iterations().stream()
                        .noneMatch(iteration -> iteration.number() == step.iteration())) {
                    throw new TckViolation("readTestRuns delivers <" + testRun.externalId() + "> with a step of"
                            + " iteration " + step.iteration() + ", which the run does not list in iterations");
                }
            }
        }
        if (runs.isEmpty()) {
            return;
        }
        //The explicit scope names test executions, not test runs
        String named = runs.get(0).testExecutionId();
        Set<String> expected = runs.stream().filter(testRun -> named.equals(testRun.testExecutionId()))
                .map(TestRunRecord::externalId).collect(Collectors.toSet());
        Set<String> delivered = ReadContract.readAll(paging, "readTestRuns(ids)", reader::readTestRuns, run,
                        ReadScope.ofIds(List.of(named)), maxPages).elements().stream()
                .map(TestRunRecord::externalId).collect(Collectors.toSet());
        if (!delivered.containsAll(expected)) {
            throw new TckViolation("readTestRuns with ReadScope.ofIds(<" + named + ">) delivered " + delivered
                    + ", expected all test runs of this test execution: " + expected);
        }
    }

    private static <T> SourcePage<T> noting(Set<String> complete, SourcePage<T> page) {
        if (page != null) {
            complete.addAll(page.completeParentIds());
        }
        return page;
    }

    private static void requireKnown(List<TestStatus> statuses, TestStatus.Scope scope, String statusId,
                                     TestRunRecord testRun) {
        if (statusId != null && !statuses.isEmpty() && statuses.stream().noneMatch(status ->
                status.id().equals(statusId) && (status.scope() == scope || status.scope() == TestStatus.Scope.BOTH))) {
            throw new TckViolation("readTestRuns delivers <" + testRun.externalId() + "> with the " + scope
                    + " status <" + statusId + ">, which readTestStatuses does not name");
        }
    }
}
