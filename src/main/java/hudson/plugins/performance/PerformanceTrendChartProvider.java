package hudson.plugins.performance;

import edu.hm.hafner.echarts.Build;
import edu.hm.hafner.echarts.BuildResult;
import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.line.LineSeries;
import edu.hm.hafner.echarts.line.LinesChartModel;
import edu.hm.hafner.echarts.line.LinesDataSet;
import edu.hm.hafner.echarts.line.SeriesBuilder;
import hudson.model.Run;
import hudson.plugins.performance.actions.PerformanceBuildAction;
import hudson.plugins.performance.reports.PerformanceReport;
import hudson.plugins.performance.reports.ThroughputReport;
import io.jenkins.plugins.echarts.JenkinsPalette;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Function;
import org.jenkinsci.plugins.variant.OptionalExtension;

/**
 * The performance trends of the reports of a build in the trends of a build: the response time and the percentage of
 * errors of each report, as on the job page, and its throughput. Only the response time and the errors of the first
 * report are shown by default.
 */
@OptionalExtension(requirePlugins = "metrics-aggregation")
public class PerformanceTrendChartProvider extends TrendChartProvider {

    static final String ID = "performance";
    static final String RESPONSE_TIME_SUFFIX = ".response-time";
    static final String ERRORS_SUFFIX = ".errors";
    static final String THROUGHPUT_SUFFIX = ".throughput";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return Messages.Report_DisplayName();
    }

    @Override
    public List<TrendChartDefinition> createCharts(Run<?, ?> run) {
        PerformanceBuildAction action = run.getAction(PerformanceBuildAction.class);
        if (action == null) {
            return List.of();
        }
        List<TrendChartDefinition> charts = new ArrayList<>();
        for (String report : reportNames(run)) {
            boolean visible = charts.isEmpty();
            TrendChartDefinition responseTime = withUrl(new TrendChartDefinition(
                    report + RESPONSE_TIME_SUFFIX,
                    Messages.PerformanceTrendChartProvider_ResponseTime(report),
                    configuration -> createResponseTimeModel(run, report, configuration)), action);
            TrendChartDefinition errors = withUrl(new TrendChartDefinition(
                    report + ERRORS_SUFFIX,
                    Messages.PerformanceTrendChartProvider_Errors(report),
                    configuration -> createErrorsModel(run, report, configuration)), action);
            TrendChartDefinition throughput = withUrl(new TrendChartDefinition(
                    report + THROUGHPUT_SUFFIX,
                    Messages.PerformanceTrendChartProvider_Throughput(report),
                    configuration -> createThroughputModel(run, report, configuration)), action);
            charts.add(visible ? responseTime : responseTime.hiddenByDefault());
            charts.add(visible ? errors : errors.hiddenByDefault());
            charts.add(throughput.hiddenByDefault());
        }
        return charts;
    }

    private static TrendChartDefinition withUrl(TrendChartDefinition chart, PerformanceBuildAction action) {
        return Optional.ofNullable(action.getUrlName()).map(chart::withUrl).orElse(chart);
    }

    /**
     * The names of the reports of a build, from the files of the build: the reports are parsed only for a chart.
     */
    static List<String> reportNames(Run<?, ?> run) {
        File[] entries = new File(run.getRootDir(), PerformanceReportMap.getPerformanceReportDirRelativePath())
                .listFiles();
        List<String> names = new ArrayList<>();
        if (entries != null) {
            for (File entry : entries) {
                if (entry.isDirectory()) {
                    String[] files = entry.list();
                    if (files != null) {
                        names.addAll(List.of(files));
                    }
                } else {
                    names.add(entry.getName());
                }
            }
        }
        names.sort(null);
        return names;
    }

    static LinesChartModel createResponseTimeModel(Run<?, ?> run, String report, ChartModelConfiguration configuration) {
        LinesDataSet dataSet = createDataSet(run, report, configuration, r -> {
            Map<String, Double> series = new LinkedHashMap<>();
            series.put(Messages.ProjectAction_Median(), (double) r.getMedian());
            series.put(Messages.ProjectAction_Average(), (double) r.getAverage());
            series.put(Messages.ProjectAction_Line90(), (double) r.get90Line());
            series.put(Messages.ProjectAction_Line95(), (double) r.get95Line());
            return series;
        });
        LinesChartModel model = new LinesChartModel(dataSet);
        model.addSeries(
                series(dataSet, Messages.ProjectAction_Median(), JenkinsPalette.BLUE),
                series(dataSet, Messages.ProjectAction_Average(), JenkinsPalette.GREEN),
                series(dataSet, Messages.ProjectAction_Line90(), JenkinsPalette.ORANGE),
                series(dataSet, Messages.ProjectAction_Line95(), JenkinsPalette.RED));
        return model;
    }

    static LinesChartModel createErrorsModel(Run<?, ?> run, String report, ChartModelConfiguration configuration) {
        LinesDataSet dataSet = createDataSet(
                run, report, configuration, r -> Map.of(Messages.ProjectAction_Errors(), r.errorPercent()));
        LinesChartModel model = new LinesChartModel(dataSet);
        model.useContinuousRangeAxis();
        model.addSeries(series(dataSet, Messages.ProjectAction_Errors(), JenkinsPalette.RED));
        return model;
    }

    static LinesChartModel createThroughputModel(
            Run<?, ?> run, String report, ChartModelConfiguration configuration) {
        LinesDataSet dataSet = createDataSet(run, report, configuration,
                r -> Map.of(Messages.ProjectAction_RequestsPerSeconds(), new ThroughputReport(r).get()));
        LinesChartModel model = new LinesChartModel(dataSet);
        model.useContinuousRangeAxis();
        model.addSeries(series(dataSet, Messages.ProjectAction_RequestsPerSeconds(), JenkinsPalette.GREEN));
        return model;
    }

    private static LinesDataSet createDataSet(Run<?, ?> run, String report, ChartModelConfiguration configuration,
            Function<PerformanceReport, Map<String, Double>> values) {
        SeriesBuilder<PerformanceReport> builder = new SeriesBuilder<>() {
            @Override
            protected Map<String, Double> computeSeries(PerformanceReport result) {
                // the builder fills in missing values, so the map must be modifiable
                return new HashMap<>(values.apply(result));
            }
        };
        return builder.createDataSet(configuration, () -> new History(run, report));
    }

    private static LineSeries series(LinesDataSet dataSet, String name, JenkinsPalette color) {
        LineSeries series = new LineSeries(
                name, color.normal(), LineSeries.StackedMode.SEPARATE_LINES, LineSeries.FilledMode.LINES);
        if (dataSet.containsSeries(name)) {
            series.addAll(dataSet.getSeries(name));
        }
        return series;
    }

    /**
     * The report of a build and of the builds before it, newest first. The reports are parsed as the chart asks for
     * them.
     */
    private static final class History implements Iterator<BuildResult<PerformanceReport>> {
        private final String report;
        private Run<?, ?> run;
        private PerformanceReport next;
        private boolean found;

        History(Run<?, ?> run, String report) {
            this.report = report;
            this.run = run;
        }

        @Override
        public boolean hasNext() {
            if (!found) {
                find();
            }
            return next != null;
        }

        @Override
        public BuildResult<PerformanceReport> next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            Build build = new Build(run.getNumber(), run.getDisplayName(), (int) (run.getTimeInMillis() / 1000));
            BuildResult<PerformanceReport> result = new BuildResult<>(build, next);
            run = run.getPreviousBuild();
            found = false;
            return result;
        }

        private void find() {
            found = true;
            next = null;
            for (; run != null; run = run.getPreviousBuild()) {
                PerformanceBuildAction action = run.getAction(PerformanceBuildAction.class);
                PerformanceReportMap reports = action != null ? action.getPerformanceReportMap() : null;
                if (reports != null && reports.getPerformanceReport(report) != null) {
                    next = reports.getPerformanceReport(report);
                    return;
                }
            }
        }
    }
}
