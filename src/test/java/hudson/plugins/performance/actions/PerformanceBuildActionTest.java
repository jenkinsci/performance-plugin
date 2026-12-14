package hudson.plugins.performance.actions;

import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.plugins.performance.PerformancePublisher;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertTrue;

@WithJenkins
class PerformanceBuildActionTest {

    @Test
    @Issue("JENKINS-76578")
    void reportsReloadedForThePageAreLoggedThroughTheControllerLog(JenkinsRule j) throws Exception {
        FreeStyleProject p = j.createFreeStyleProject();
        p.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                build.getWorkspace().child("test.csv").copyFrom(getClass().getResource("/JMeterCsvResults.csv"));
                return true;
            }
        });
        p.getPublishersList().add(new PerformancePublisher("test.csv"));
        FreeStyleBuild build = j.buildAndAssertSuccess(p);
        PerformanceBuildAction action = build.getAction(PerformanceBuildAction.class);
        // forget the reports, as after a restart or once they have been garbage collected
        action.setPerformanceReportMap(null);

        List<String> messages = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                messages.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger("hudson.plugins.performance");
        logger.addHandler(handler);
        try {
            action.getPerformanceReportMap();
        } finally {
            logger.removeHandler(handler);
        }

        assertTrue(
                messages.stream().anyMatch(m -> m.contains("Performance: Parsing report file")),
                "messages logged: " + messages);
    }
}
