package hudson.plugins.performance;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.line.LineSeries;
import edu.hm.hafner.echarts.line.LinesChartModel;
import hudson.ExtensionList;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.apache.commons.io.IOUtils;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * The performance trends in the trends of a build.
 */
@WithJenkins
class PerformanceTrendChartProviderTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void providerIsRegistered() {
        assertThat(ExtensionList.lookup(TrendChartProvider.class),
                hasItem(instanceOf(PerformanceTrendChartProvider.class)));
    }

    @Test
    void chartsOfBuildWithReport() throws Exception {
        URL url = getClass().getResource("/JMeterResults.jtl");
        String report = IOUtils.toString(url, StandardCharsets.UTF_8);
        WorkflowJob job = j.createProject(WorkflowJob.class, "p");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'results.jtl', text: '''" + report + "'''\n"
                        + "perfReport sourceDataFiles: 'results.jtl' }", true));
        j.buildAndAssertSuccess(job);
        j.buildAndAssertSuccess(job);
        WorkflowRun last = j.buildAndAssertSuccess(job);

        List<TrendChartDefinition> charts = new PerformanceTrendChartProvider().createCharts(last);

        assertThat(charts.stream().map(TrendChartDefinition::getId).toList(), contains(
                "results.jtl.response-time", "results.jtl.errors", "results.jtl.throughput"));
        assertThat(charts.stream().map(TrendChartDefinition::isVisibleByDefault).toList(),
                contains(true, true, false));
        assertThat(charts.get(0).getUrl(), is(Optional.of("performance")));
        assertThat(charts.get(1).createModel(new ChartModelConfiguration()), containsString("\"errors\""));

        LinesChartModel responseTime = PerformanceTrendChartProvider.createResponseTimeModel(
                last, "results.jtl", new ChartModelConfiguration());
        assertThat(responseTime.getBuildNumbers(), contains(1, 2, 3));
        assertThat(responseTime.getSeries().stream().map(LineSeries::getName).toList(),
                contains("median", "average", "90% line", "95% line"));
        assertThat(responseTime.getSeries().get(0).getData().size(), is(3));

        LinesChartModel lastTwo = PerformanceTrendChartProvider.createErrorsModel(
                last, "results.jtl", new ChartModelConfiguration(ChartModelConfiguration.AxisType.BUILD, 2, 0));
        assertThat(lastTwo.getBuildNumbers(), contains(2, 3));
    }

    @Test
    void noChartsWithoutReport() throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "none");
        job.setDefinition(new CpsFlowDefinition("echo 'no report'", true));

        assertThat(new PerformanceTrendChartProvider().createCharts(j.buildAndAssertSuccess(job)), is(empty()));
    }
}
