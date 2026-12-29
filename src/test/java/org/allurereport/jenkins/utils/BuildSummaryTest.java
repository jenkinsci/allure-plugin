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
package org.allurereport.jenkins.utils;

import hudson.model.Result;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class BuildSummaryTest {

    private static final String FAILED = "failed";
    private static final String PASSED = "passed";
    private static final String SKIPPED = "skipped";
    private static final String BROKEN = "broken";
    private static final String UNKNOWN = "unknown";

    @Test
    public void shouldReturnZeroWhenStatisticsMapIsNull() {
        final BuildSummary summary = new BuildSummary().withStatistics(null);

        assertThat(summary.getFailedCount()).isZero();
        assertThat(summary.getPassedCount()).isZero();
        assertThat(summary.getSkipCount()).isZero();
        assertThat(summary.getBrokenCount()).isZero();
        assertThat(summary.getUnknownCount()).isZero();
        assertThat(summary.getResult()).isEqualTo(Result.SUCCESS);
    }

    @Test
    public void shouldReturnZeroWhenStatisticKeyIsMissing() {
        final Map<String, Integer> statistics = new HashMap<>();
        statistics.put(PASSED, 5);
        final BuildSummary summary = new BuildSummary().withStatistics(statistics);

        assertThat(summary.getPassedCount()).isEqualTo(5);
        assertThat(summary.getFailedCount()).isZero();
        assertThat(summary.getSkipCount()).isZero();
        assertThat(summary.getBrokenCount()).isZero();
        assertThat(summary.getUnknownCount()).isZero();
        assertThat(summary.getResult()).isEqualTo(Result.SUCCESS);
    }

    @Test
    public void shouldReturnZeroWhenStatisticValueIsExplicitlyNull() {
        final Map<String, Integer> statistics = new HashMap<>();
        statistics.put(FAILED, null);
        statistics.put(PASSED, null);
        statistics.put(SKIPPED, null);
        statistics.put(BROKEN, null);
        statistics.put(UNKNOWN, null);
        final BuildSummary summary = new BuildSummary().withStatistics(statistics);

        assertThat(summary.getFailedCount()).isZero();
        assertThat(summary.getPassedCount()).isZero();
        assertThat(summary.getSkipCount()).isZero();
        assertThat(summary.getBrokenCount()).isZero();
        assertThat(summary.getUnknownCount()).isZero();
        assertThat(summary.getResult()).isEqualTo(Result.SUCCESS);
    }

    @Test
    public void shouldReturnConfiguredValuesWhenStatisticsAreNonNull() {
        final Map<String, Integer> statistics = new HashMap<>();
        statistics.put(FAILED, 2);
        statistics.put(PASSED, 10);
        statistics.put(SKIPPED, 3);
        statistics.put(BROKEN, 1);
        statistics.put(UNKNOWN, 4);
        final BuildSummary summary = new BuildSummary().withStatistics(statistics);

        assertThat(summary.getFailedCount()).isEqualTo(2);
        assertThat(summary.getPassedCount()).isEqualTo(10);
        assertThat(summary.getSkipCount()).isEqualTo(3);
        assertThat(summary.getBrokenCount()).isEqualTo(1);
        assertThat(summary.getUnknownCount()).isEqualTo(4);
        assertThat(summary.getResult()).isEqualTo(Result.UNSTABLE);
    }
}
