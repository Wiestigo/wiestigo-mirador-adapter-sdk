package unit;

import com.io_elements.layer_infrastructure.database_schema.element.ElementArtifact;
import com.rmm.adapter.api.AdapterApiVersion;
import com.rmm.adapter.api.AdapterCapabilities;
import com.rmm.adapter.api.AdapterContext;
import com.rmm.adapter.api.AdapterDescriptor;
import com.rmm.adapter.api.AdapterException;
import com.rmm.adapter.api.AdapterInstance;
import com.rmm.adapter.api.HierarchyModel;
import com.rmm.adapter.api.PageCursor;
import com.rmm.adapter.api.ReadScope;
import com.rmm.adapter.api.SourcePage;
import com.rmm.adapter.api.SourceReader;
import com.rmm.adapter.api.SyncDirection;
import com.rmm.adapter.api.SyncPhase;
import com.rmm.adapter.api.SyncRunContext;
import com.rmm.adapter.api.TargetWriter;
import com.rmm.adapter.api.TestExecutionRecord;
import com.rmm.adapter.api.TestRunRecord;
import com.rmm.adapter.api.TestStatus;
import com.rmm.adapter.api.TestStepResult;
import com.rmm.adapter.api.ToolAdapter;
import com.rmm.adapter.tck.AdapterContractTest;
import com.rmm.adapter.tck.TckViolation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the checks of the read phases for test executions and test runs, each with a reader that breaks one rule. */
public class TestTestPhasesContract {

    private static class ArtifactReader implements SourceReader {
        @Override
        public SourcePage<ElementArtifact> readArtifacts(SyncRunContext context, ReadScope scope, PageCursor cursor) {
            return SourcePage.empty();
        }
    }

    /** One test execution with one test run; subclasses break a rule. */
    private static class TestReader extends ArtifactReader {
        String executionOfRun = "TE-1";
        String status = "PASS";
        String stepStatus = "PASS";
        boolean scopeNamesRuns;
        boolean executionScopeIgnored;
        boolean deltaFails;
        Integer iteration;
        List<String> complete = List.of("TE-1");
        List<TestStatus> statuses = List.of(status("PASS"));
        Set<String> existing;

        @Override
        public Optional<Set<String>> readExistingIds(SyncRunContext context, SyncPhase phase) {
            return phase == SyncPhase.TEST_EXECUTIONS ? Optional.ofNullable(existing) : Optional.empty();
        }

        static TestStatus status(String id) {
            return new TestStatus(id, null, true, TestStatus.Effect.PASSED, null, null);
        }

        @Override
        public List<TestStatus> readTestStatuses(SyncRunContext context) {
            return statuses;
        }

        @Override
        public SourcePage<TestExecutionRecord> readTestExecutions(SyncRunContext context, ReadScope scope,
                                                                  PageCursor cursor) {
            if (executionScopeIgnored && scope.isExplicit()) {
                return SourcePage.empty();
            }
            return page(List.of(new TestExecutionRecord("TE-1", null, null, null, null, null, null,
                    TestExecutionRecord.State.PLANNED, null, null, null, null)), List.of());
        }

        @Override
        public SourcePage<TestRunRecord> readTestRuns(SyncRunContext context, ReadScope scope, PageCursor cursor)
                throws AdapterException {
            if (deltaFails && scope.isDelta()) {
                throw new AdapterException("no delta");
            }
            if (scope.isExplicit() && !scope.elementIds().contains(scopeNamesRuns ? "TR-1" : executionOfRun)) {
                return SourcePage.empty();
            }
            return page(List.of(new TestRunRecord("TR-1", executionOfRun, "TC-1", null, null, status, null, null,
                    null, null, null, null, List.of(new TestStepResult(1, iteration, null, stepStatus, null, null,
                    null, null, null, null, null)), null, null, null, null)), complete);
        }

        private static <T> SourcePage<T> page(List<T> elements, List<String> complete) {
            return new SourcePage<>(elements, List.of(), elements.size(), null, true, List.of(), complete);
        }
    }

    private static String violation(TestReader reader) {
        return assertThrows(TckViolation.class, () -> suite(reader).everyReadPhaseTerminatesWithSaneCursors())
                .getMessage();
    }

    @Test
    public void aReaderThatKeepsTheRulesPasses() {
        assertDoesNotThrow(() -> suite(new TestReader()).everyReadPhaseTerminatesWithSaneCursors());
        TestReader withoutStatuses = new TestReader();
        withoutStatuses.statuses = List.of();
        assertDoesNotThrow(() -> suite(withoutStatuses).everyReadPhaseTerminatesWithSaneCursors());
    }

    @Test
    public void aTestRunOfAnUnknownTestExecutionFails() {
        TestReader reader = new TestReader();
        reader.executionOfRun = "TE-9";
        assertTrue(violation(reader).contains("<TE-9>"));
    }

    @Test
    public void aListOfExistingIdsMustNameWhatIsDelivered() {
        TestReader reader = new TestReader();
        reader.existing = Set.of("TE-1", "TE-2");
        assertDoesNotThrow(() -> suite(reader).everyReadPhaseTerminatesWithSaneCursors());
        reader.existing = Set.of("TE-2");
        assertTrue(violation(reader).contains("omits [TE-1]"));
    }

    @Test
    public void aStatusOutsideTheListFails() {
        TestReader run = new TestReader();
        run.status = "BLOCKED";
        assertTrue(violation(run).contains("<BLOCKED>"));
        TestReader step = new TestReader();
        step.stepStatus = "SKIPPED";
        assertTrue(violation(step).contains("<SKIPPED>"));
    }

    @Test
    public void aStatusListWithARepeatedIdOrNoListFails() {
        TestReader repeated = new TestReader();
        repeated.statuses = List.of(TestReader.status("PASS"), TestReader.status("PASS"));
        assertTrue(violation(repeated).contains("twice"));
        TestReader none = new TestReader();
        none.statuses = null;
        assertTrue(violation(none).contains("readTestStatuses returned null"));
    }

    /** Two lists with the same id pass, each with its scope; a step status does not serve a run. */
    @Test
    public void runAndStepStatusesHaveTheirOwnIds() {
        TestReader both = new TestReader();
        both.statuses = List.of(scoped("PASS", TestStatus.Scope.RUN), scoped("PASS", TestStatus.Scope.STEP));
        assertDoesNotThrow(() -> suite(both).everyReadPhaseTerminatesWithSaneCursors());
        TestReader onlySteps = new TestReader();
        onlySteps.statuses = List.of(scoped("PASS", TestStatus.Scope.STEP));
        assertTrue(violation(onlySteps).contains("RUN status <PASS>"));
    }

    private static TestStatus scoped(String id, TestStatus.Scope scope) {
        return new TestStatus(id, null, null, null, null, scope);
    }

    @Test
    public void completeParentIdsThatNameTestRunsFail() {
        TestReader reader = new TestReader();
        reader.complete = List.of("TR-1");
        assertTrue(violation(reader).contains("completeParentIds"));
    }

    @Test
    public void aStepOfAnUnlistedIterationFails() {
        TestReader reader = new TestReader();
        reader.iteration = 2;
        assertTrue(violation(reader).contains("iteration 2"));
    }

    @Test
    public void testExecutionsThatIgnoreAnExplicitScopeFail() {
        TestReader reader = new TestReader();
        reader.executionScopeIgnored = true;
        assertTrue(violation(reader).contains("readTestExecutions with ReadScope.ofIds(<TE-1>)"));
    }

    @Test
    public void aDeclaredDeltaReadCoversTheTestPhases() {
        TestReader reader = new TestReader();
        reader.deltaFails = true;
        assertThrows(AdapterException.class, () -> suite(reader).everyReadPhaseTerminatesWithSaneCursors());
    }

    @Test
    public void anExplicitScopeThatIsReadAsTestRunIdsFails() {
        TestReader reader = new TestReader();
        reader.scopeNamesRuns = true;
        assertTrue(violation(reader).contains("ReadScope.ofIds(<TE-1>)"));
    }

    @Test
    public void aDeclaredTestPhaseNeedsItsHook() {
        String message = assertThrows(TckViolation.class, () -> suite(new ArtifactReader())
                .bindYieldsAnInstanceConsistentWithTheCapabilities()).getMessage();
        assertTrue(message.contains("reads TEST_EXECUTIONS") && message.contains("readTestExecutions"), message);
    }

    private static AdapterContractTest suite(SourceReader reader) {
        ToolAdapter adapter = new ToolAdapter() {
            @Override
            public AdapterDescriptor descriptor() {
                return new AdapterDescriptor("TESTTOOL", "Test Tool", "1.0.0", AdapterApiVersion.MAJOR,
                        new AdapterCapabilities(Set.of(SyncDirection.TO_RMM), HierarchyModel.FLAT, false, false,
                                false, true, Set.of(SyncPhase.ARTIFACTS, SyncPhase.TEST_EXECUTIONS,
                                SyncPhase.TEST_RUNS), Set.of(), Set.of(), null), List.of(), List.of(), 2);
            }

            @Override
            public AdapterInstance bind(AdapterContext context) {
                return new AdapterInstance() {
                    @Override
                    public Optional<SourceReader> reader() {
                        return Optional.of(reader);
                    }

                    @Override
                    public Optional<TargetWriter> writer() {
                        return Optional.empty();
                    }
                };
            }
        };
        return new AdapterContractTest() {
            @Override
            protected ToolAdapter adapter() {
                return adapter;
            }

            @Override
            protected Optional<SyncRunContext> liveRunContext() {
                return Optional.of(new SyncRunContext(UUID.randomUUID(), "PRJ-1"));
            }
        };
    }
}
