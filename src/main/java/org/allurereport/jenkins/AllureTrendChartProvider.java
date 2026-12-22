/*
 *  Copyright 2016-2023 Qameta Software OÜ
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.allurereport.jenkins;

import edu.hm.hafner.echarts.Build;
import edu.hm.hafner.echarts.BuildResult;
import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.LineSeries;
import edu.hm.hafner.echarts.LinesChartModel;
import edu.hm.hafner.echarts.LinesDataSet;
import edu.hm.hafner.echarts.SeriesBuilder;
import hudson.model.Run;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import org.jenkinsci.plugins.variant.OptionalExtension;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Provides the trend of the Allure results, the number of failed, broken, passed, skipped, and unknown tests of each
 * build, for the trend dashboard of the Metrics Aggregation plugin. The chart shows the same values as the trend on the
 * classic job page and links to the Allure report of the build. The values of a build are read from its summary.
 */
@OptionalExtension(requirePlugins = "metrics-aggregation", ordinal = -10)
public final class AllureTrendChartProvider extends TrendChartProvider {

    static final String ID = "allure";

    static final String RESULTS_ID = "results";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return Messages.AllureReportPlugin_Title();
    }

    @Override
    public List<TrendChartDefinition> createCharts(final Run<?, ?> run) {
        final AllureReportBuildAction action = run.getAction(AllureReportBuildAction.class);
        if (action == null) {
            return List.of();
        }
        final TrendChartDefinition chart = new TrendChartDefinition(RESULTS_ID,
                Messages.AllureTrendChartProvider_Results(), configuration -> createModel(run, configuration));
        return List.of(Optional.ofNullable(action.getUrlName()).map(chart::withUrl).orElse(chart));
    }

    private static List<LineSeries> createSeries() {
        return List.of(
                createSeries(Messages.AllureTrendChartProvider_Failed(), "#fd5a3e"),
                createSeries(Messages.AllureTrendChartProvider_Broken(), "#ffd050"),
                createSeries(Messages.AllureTrendChartProvider_Passed(), "#97cc64"),
                createSeries(Messages.AllureTrendChartProvider_Skipped(), "#aaaaaa"),
                createSeries(Messages.AllureTrendChartProvider_Unknown(), "#d35ebe"));
    }

    private static LineSeries createSeries(final String name, final String color) {
        return new LineSeries(name, color, LineSeries.StackedMode.STACKED, LineSeries.FilledMode.FILLED);
    }

    private static LinesChartModel createModel(final Run<?, ?> run,
                                               final ChartModelConfiguration configuration) {
        final List<LineSeries> series = createSeries();
        final LinesDataSet dataSet = new ResultsSeriesBuilder(series).createDataSet(configuration, () -> history(run));
        final LinesChartModel model = new LinesChartModel(dataSet);
        for (final LineSeries line : series) {
            line.addAll(dataSet.getSeries(line.getName()));
            model.addSeries(line);
        }
        return model;
    }

    /**
     * The results of the given build and of its previous builds with results, newest first. The previous builds are
     * loaded only as far as the chart iterates.
     */
    private static Iterator<BuildResult<AllureReportBuildAction>> history(final Run<?, ?> run) {
        return Stream.<Run<?, ?>>iterate(run, Objects::nonNull, Run::getPreviousBuild)
                .map(AllureTrendChartProvider::toBuildResult)
                .flatMap(Optional::stream)
                .iterator();
    }

    private static Optional<BuildResult<AllureReportBuildAction>> toBuildResult(final Run<?, ?> build) {
        return Optional.ofNullable(build.getAction(AllureReportBuildAction.class))
                .map(action -> new BuildResult<>(new Build(build.getNumber(), build.getDisplayName(),
                        (int) TimeUnit.MILLISECONDS.toSeconds(build.getStartTimeInMillis())), action));
    }

    /**
     * Computes the values of the series of a build from the summary of its Allure report.
     */
    private static final class ResultsSeriesBuilder extends SeriesBuilder<AllureReportBuildAction> {

        private final List<LineSeries> series;

        ResultsSeriesBuilder(final List<LineSeries> series) {
            super();
            this.series = series;
        }

        @Override
        protected Map<String, Integer> computeSeries(final AllureReportBuildAction action) {
            final List<Long> values = List.of(action.getFailedCount(), action.getBrokenCount(),
                    action.getPassedCount(), action.getSkipCount(), action.getUnknownCount());
            final Map<String, Integer> result = new LinkedHashMap<>();
            for (int i = 0; i < series.size(); i++) {
                result.put(series.get(i).getName(), values.get(i).intValue());
            }
            return result;
        }
    }
}
