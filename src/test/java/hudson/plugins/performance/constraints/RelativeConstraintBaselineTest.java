package hudson.plugins.performance.constraints;

import hudson.Launcher;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.plugins.performance.PerformancePublisher;
import hudson.plugins.performance.constraints.AbstractConstraint.Escalation;
import hudson.plugins.performance.constraints.AbstractConstraint.Metric;
import hudson.plugins.performance.constraints.AbstractConstraint.Operator;
import hudson.plugins.performance.constraints.blocks.PreviousResultsBlock;
import hudson.plugins.performance.constraints.blocks.TestCaseBlock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.TestBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.io.IOException;
import java.util.List;

/**
 * Tests which build a {@link RelativeConstraint} compares with if it uses the baseline build.
 */
@WithJenkins
class RelativeConstraintBaselineTest {

    private static final String REPORT = "TEST-result.xml";

    private JenkinsRule j;
    private FreeStyleProject project;
    private int seconds;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        project = j.createFreeStyleProject();
        project.getBuildersList().add(new TestBuilder() {
            @Override
            public boolean perform(AbstractBuild<?, ?> build, Launcher launcher, BuildListener listener)
                    throws InterruptedException, IOException {
                build.getWorkspace().child(REPORT).write(
                        "<testsuite><testcase classname=\"c\" name=\"t\" time=\"" + seconds + "\"/></testsuite>",
                        "UTF-8");
                return true;
            }
        });
    }

    @Test
    void comparesWithBuildOfBaselineNumber() throws Exception {
        setBaselineBuild(1);
        build(1);
        build(5);
        build(5);

        FreeStyleBuild build = build(2);

        j.assertBuildStatus(Result.FAILURE, build);
        j.assertLogContains("Average of all test cases must not be greater than 1100.0", build);
    }

    @Test
    void comparesWithPreviousBuildWithoutBaselineNumber() throws Exception {
        setBaselineBuild(0);
        build(1);
        build(5);

        FreeStyleBuild build = build(4);

        j.assertBuildStatus(Result.SUCCESS, build);
        j.assertLogContains("Average of all test cases must not be greater than 5500.0", build);
    }

    @Test
    void failsIfBaselineBuildDoesNotExist() throws Exception {
        setBaselineBuild(10);
        build(1);

        FreeStyleBuild build = build(1);

        j.assertBuildStatus(Result.FAILURE, build);
        j.assertLogContains("There were no builds found to evaluate!", build);
    }

    private void setBaselineBuild(int number) {
        RelativeConstraint constraint = new RelativeConstraint(Metric.AVERAGE, Operator.NOT_GREATER, REPORT,
                Escalation.ERROR, false, new TestCaseBlock(""), new PreviousResultsBlock("BASELINE", "", "", ""), 10);
        constraint.setSpecifiedTestCase(false);
        PerformancePublisher publisher = new PerformancePublisher(REPORT);
        publisher.setModeEvaluation(true);
        publisher.setConstraints(List.of(constraint));
        publisher.setBaselineBuild(number);
        project.getPublishersList().add(publisher);
    }

    private FreeStyleBuild build(int averageInSeconds) throws Exception {
        seconds = averageInSeconds;
        return project.scheduleBuild2(0).get();
    }
}
