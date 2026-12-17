package hudson.plugins.performance;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import hudson.model.User;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.apache.commons.io.IOUtils;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * The performance trend on the job page. With the new job page and the new build page, the job page has no trend: the
 * job's Performance Trend page shows it.
 */
@WithJenkins
class PerformanceTrendOnNewPagesTest {

    private static final String TREND = "performance/respondingTimeGraph";

    private JenkinsRule j;

    private WorkflowJob job;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById("classic", true);
        User.getById("newjob", true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-job-page.flag", "true")));
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "true", "new-build-page.flag", "true")));

        URL url = getClass().getResource("/JMeterResults.jtl");
        String report = IOUtils.toString(url, StandardCharsets.UTF_8);
        job = j.createProject(WorkflowJob.class, "p");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'results.jtl', text: '''" + report + "'''\n"
                        + "perfReport sourceDataFiles: 'results.jtl' }", true));
        j.buildAndAssertSuccess(job);
        j.buildAndAssertSuccess(job);
    }

    @Test
    void newJobAndBuildPagesHaveNoTrend() throws Exception {
        assumeTrue(hasNewJobPage(), "Jenkins has the new job page");
        assertThat(jobPage("alice"), not(containsString(TREND)));
    }

    @Test
    void newJobPageWithClassicBuildPageShowsTrend() throws Exception {
        assertThat(jobPage("newjob"), containsString(TREND));
    }

    @Test
    void classicJobPageShowsTrend() throws Exception {
        assertThat(jobPage("classic"), containsString(TREND));
    }

    /**
     * Whether Jenkins has the new job page, i.e. is 2.533 or newer.
     */
    private static boolean hasNewJobPage() {
        try {
            Class.forName("jenkins.model.experimentalflags.NewJobPageUserExperimentalFlag");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private String jobPage(String user) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.getPage(job).asXml();
        }
    }
}
