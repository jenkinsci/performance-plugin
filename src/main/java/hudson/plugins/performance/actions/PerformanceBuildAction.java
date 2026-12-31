package hudson.plugins.performance.actions;

import hudson.model.Action;
import hudson.model.Run;
import hudson.plugins.performance.Messages;
import hudson.plugins.performance.PerformanceReportMap;
import hudson.plugins.performance.parsers.PerformanceReportParser;
import hudson.util.LogTaskListener;
import org.kohsuke.stapler.StaplerProxy;

import java.io.IOException;
import java.io.PrintStream;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PerformanceBuildAction implements Action, StaplerProxy {
    private final Run<?, ?> build;

    /**
     * Configured parsers used to parse reports in this build.
     * For compatibility reasons, this can be null.
     */
    private final List<PerformanceReportParser> parsers;

    private transient final PrintStream hudsonConsoleWriter;

    private transient WeakReference<PerformanceReportMap> performanceReportMap;

    private static final Logger logger = Logger.getLogger(PerformanceBuildAction.class.getName());


    public PerformanceBuildAction(Run<?, ?> pBuild, PrintStream logger,
                                  List<PerformanceReportParser> parsers) {
        build = pBuild;
        hudsonConsoleWriter = logger;
        this.parsers = parsers;
    }

    public PerformanceReportParser getParserByDisplayName(String displayName) {
        if (parsers != null)
            for (PerformanceReportParser parser : parsers)
                if (parser.getDescriptor().getDisplayName().equals(displayName))
                    return parser;
        return null;
    }

    public String getDisplayName() {
        return Messages.BuildAction_DisplayName();
    }

    public String getIconFileName() {
        return "graph.gif";
    }

    public String getUrlName() {
        return "performance";
    }

    public PerformanceReportMap getTarget() {
        return getPerformanceReportMap(true);
    }

    public Run<?, ?> getBuild() {
        return build;
    }

    public PrintStream getHudsonConsoleWriter() {
        return hudsonConsoleWriter;
    }

    public synchronized PerformanceReportMap getPerformanceReportMap() {
        return getPerformanceReportMap(true);
    }

    public synchronized PerformanceReportMap getPerformanceReportMap(boolean isInitNextLevel) {
        PerformanceReportMap reportMap = null;
        synchronized(this) {
            WeakReference<PerformanceReportMap> wr = this.performanceReportMap;
            if (wr != null) {
                reportMap = wr.get();
                // Reports loaded for the page of a later build are not compared with their previous build
                if (reportMap != null && (reportMap.isTopLevel() || !isInitNextLevel)) {
                    return reportMap;
                }
            }
        }
        try {
            // Reports are reloaded here for a page, not a build, so their messages belong in the controller log
            reportMap = new PerformanceReportMap(this, new LogTaskListener(logger, Level.INFO), isInitNextLevel);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Error creating new PerformanceReportMap()", e);
        }
        this.performanceReportMap = new WeakReference<>(reportMap);
        return reportMap;
    }

    public synchronized void setPerformanceReportMap(WeakReference<PerformanceReportMap> performanceReportMap) {
        synchronized(this) {
            this.performanceReportMap = performanceReportMap;
        }
    }
}
