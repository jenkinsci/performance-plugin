package hudson.plugins.performance.parsers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.jvnet.hudson.test.Issue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;


public class ParserDetectorTest {

    @Test
    void testFlow() throws Exception {
        String filePath;

        filePath = getClass().getResource("/TaurusXMLReport.xml").toURI().getPath();
        assertEquals(TaurusParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/JMeterResults.jtl").toURI().getPath();
        assertEquals(JMeterParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/TEST-JUnitResults.xml").toURI().getPath();
        assertEquals(JUnitParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/IagoResults.log").toURI().getPath();
        assertEquals(IagoParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/WrkResultsQuick.wrk").toURI().getPath();
        assertEquals(WrkSummarizerParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/JMeterCsvResults.csv").toURI().getPath();
        assertEquals(JMeterCsvParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/summary.log").toURI().getPath();
        assertEquals(JmeterSummarizerParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/lr-session.mdb").toURI().getPath();
        assertEquals(LoadRunnerParser.class.getSimpleName(), ParserDetector.detect(filePath));

        filePath = getClass().getResource("/test_results_stats.csv").toURI().getPath();
        assertEquals(LocustParser.class.getSimpleName(), ParserDetector.detect(filePath));
    }

    // wrk prints the duration in seconds or minutes
    @ParameterizedTest
    @ValueSource(strings = {"30s", "1m", "60m"})
    void testWrkDurations(String duration, @TempDir Path dir) throws Exception {
        Path report = Files.writeString(dir.resolve("report.txt"),
                "Running " + duration + " test @ http://127.0.0.1:8080/index.html\n  12 threads and 400 connections\n");

        assertEquals(WrkSummarizerParser.class.getSimpleName(), ParserDetector.detect(report.toString()));
    }

    @Issue("JENKINS-44317")
    @Test
    void testIssue44317() throws Exception {
        String filePath = getClass().getResource("/TEST-results.xml").toURI().getPath();
        assertEquals(JUnitParser.class.getSimpleName(), ParserDetector.detect(filePath));
    }

    @Issue("JENKINS-45723")
    @Test
    void testIssue45723() throws Exception {
        String filePath = getClass().getResource("/TEST-JUnitResults-success-failure-error.xml").toURI().getPath();
        assertEquals(JUnitParser.class.getSimpleName(), ParserDetector.detect(filePath));
    }

    @Issue("JENKINS-47808")
    @Test
    void testIssue() throws Exception {
        assertEquals(JMeterParser.class.getSimpleName(), ParserDetector.detectXMLFileType(getHugeJMeterInputStream()));
    }

    public static InputStream getHugeJMeterInputStream() {
        return new SequenceInputStream(getPrefixInputStream(), getInfiniteSampleInputStream());
    }

    private static ByteArrayInputStream getPrefixInputStream() {
        return new ByteArrayInputStream("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<testResults version=\"1.2\">".getBytes(
                StandardCharsets.UTF_8));
    }

    private static InputStream getInfiniteSampleInputStream() {
        return repeat("<httpSample t=\"289\" lt=\"289\" ts=\"1509447454646\" s=\"true\" lb=\"test\" rc=\"200\" rm=\"OK\" tn=\"test\" dt=\"text\" by=\"1410\"/>".getBytes(
                StandardCharsets.UTF_8), Integer.MAX_VALUE);
    }

    public static InputStream repeat(final byte[] sample, final int times) {
        return new InputStream() {
            private long pos = 0;
            private final long total = (long)sample.length * times;

            public int read() throws IOException {
                return pos < total ? sample[(int)(pos++ % sample.length)] : -1;
            }
        };
    }
}