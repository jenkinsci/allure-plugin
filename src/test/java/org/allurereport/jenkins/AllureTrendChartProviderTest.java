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

import edu.hm.hafner.echarts.ChartModelConfiguration;
import hudson.ExtensionList;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import net.sf.json.JSONObject;
import org.allurereport.jenkins.utils.BuildSummary;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The trend of the Allure results in the trend dashboard of the Metrics Aggregation plugin.
 */
public class AllureTrendChartProviderTest {

    private static final String SERIES = "series";

    private static final String JOB = "p";

    private static final String PASSED = "passed";

    @Rule
    public JenkinsRule j = new JenkinsRule();

    @Test
    public void buildWithoutReportHasNoCharts() throws Exception {
        final FreeStyleBuild build = j.buildAndAssertSuccess(j.createFreeStyleProject(JOB));

        assertThat(ExtensionList.lookup(TrendChartProvider.class)).contains(provider());
        assertThat(provider().createCharts(build)).isEmpty();
    }

    @Test
    public void createsTrendOfBuildsWithReport() throws Exception {
        final FreeStyleProject project = j.createFreeStyleProject(JOB);
        j.buildAndAssertSuccess(project);
        addReport(j.buildAndAssertSuccess(project), Map.of(PASSED, 3, "failed", 1));
        j.buildAndAssertSuccess(project);
        addReport(j.buildAndAssertSuccess(project), Map.of(PASSED, 4, "broken", 2));
        final FreeStyleBuild last = addReport(j.buildAndAssertSuccess(project), Map.of(PASSED, 5, "skipped", 1));

        final List<TrendChartDefinition> charts = provider().createCharts(last);
        assertThat(charts).extracting(TrendChartDefinition::getId).containsExactly("results");
        assertThat(charts.get(0).getUrl()).contains("allure");

        final JSONObject model = JSONObject.fromObject(charts.get(0).createModel(new ChartModelConfiguration()));
        final List<Object> buildNumbers = model.getJSONArray("buildNumbers");
        assertThat(buildNumbers).containsExactly(2, 4, 5);
        final List<Object> names = model.getJSONArray(SERIES).stream()
                .map(series -> ((JSONObject) series).get("name"))
                .toList();
        assertThat(names).containsExactly("Failed", "Broken", "Passed", "Skipped", "Unknown");
        assertThat(data(model, 0)).containsExactly(1, 0, 0);
        assertThat(data(model, 1)).containsExactly(0, 2, 0);
        assertThat(data(model, 2)).containsExactly(3, 4, 5);
        assertThat(data(model, 3)).containsExactly(0, 0, 1);
    }

    private static AllureTrendChartProvider provider() {
        return ExtensionList.lookupSingleton(AllureTrendChartProvider.class);
    }

    private static List<Object> data(final JSONObject model, final int index) {
        return model.getJSONArray(SERIES).getJSONObject(index).getJSONArray("data");
    }

    private static FreeStyleBuild addReport(final FreeStyleBuild build, final Map<String, Integer> statistics)
            throws Exception {
        build.addAction(new AllureReportBuildAction(new BuildSummary().withStatistics(statistics), false));
        build.save();
        return build;
    }
}
