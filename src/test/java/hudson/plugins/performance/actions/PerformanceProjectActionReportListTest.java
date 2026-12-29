package hudson.plugins.performance.actions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hudson.model.Job;
import hudson.model.Run;
import hudson.plugins.performance.PerformanceReportMap;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PerformanceProjectActionReportListTest {

    private static final List<String> REPORTS = List.of("a.jtl", "b.jtl", "c.jtl", "d.xml");

    @TempDir
    private File buildDir;

    private PerformanceProjectAction action;

    @BeforeEach
    void setUp() throws Exception {
        Path reportDir = buildDir.toPath().resolve(PerformanceReportMap.getPerformanceReportDirRelativePath());
        Path jmeterDir = Files.createDirectories(reportDir.resolve("JMeter"));
        for (String report : List.of("c.jtl", "a.jtl", "b.jtl")) {
            Files.createFile(jmeterDir.resolve(report));
        }
        Files.createFile(reportDir.resolve("d.xml"));

        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(buildDir);
        Job<?, ?> job = mock(Job.class);
        doReturn(build).when(job).getLastBuild();
        action = new PerformanceProjectAction(job);
    }

    @Test
    void reportsAreSorted() {
        assertEquals(REPORTS, action.getPerformanceReportList());
    }

    @Test
    void concurrentRequestsDoNotAffectEachOther() throws Exception {
        // The project page requests several graphs at once, and they all use the same action.
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            Callable<Void> requests = () -> {
                for (int i = 0; i < 200; i++) {
                    assertEquals(REPORTS, action.getPerformanceReportList());
                }
                return null;
            };
            List<Future<Void>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                results.add(executor.submit(requests));
            }
            for (Future<Void> result : results) {
                result.get();
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
