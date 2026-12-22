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

import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.User;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.allurereport.jenkins.utils.BuildSummary;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Allure report on the new job and build pages. The new build page links to the report of the build in its
 * details. With the new job page and the new build page, the job page has no trend.
 */
public class AllureNewPagesTest {

    private static final String TREND = "alt=\"Allure results trend\"";
    private static final String CLASSIC = "classic";
    private static final String NEW_JOB_PAGE = "newjob";
    private static final String NEW_PAGES = "alice";
    private static final String NEW_JOB_PAGE_FLAG = "new-job-page.flag";
    private static final String TRUE = "true";
    private static final String REPORT = "Allure Report";

    @Rule
    public JenkinsRule j = new JenkinsRule();

    private FreeStyleProject project;

    private FreeStyleBuild build;

    @Before
    public void setUp() throws Exception {
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById(CLASSIC, true);
        User.getById(NEW_JOB_PAGE, true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of(NEW_JOB_PAGE_FLAG, TRUE)));
        User.getById(NEW_PAGES, true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of(NEW_JOB_PAGE_FLAG, TRUE, "new-build-page.flag", TRUE)));

        project = j.createFreeStyleProject("p");
        for (int i = 0; i < 2; i++) {
            build = j.buildAndAssertSuccess(project);
            build.addAction(new AllureReportBuildAction(new BuildSummary(), false));
            build.save();
        }
    }

    @Test
    public void newBuildPageLinksToReportInDetails() throws Exception {
        final HtmlPage page = page(NEW_PAGES, build.getUrl());

        final List<DomNode> details = page.querySelectorAll("a.jenkins-details__item[href$='/" + build.getUrl()
                + "allure/']");
        assertThat(details).hasSize(1);
        assertThat(details.get(0).getTextContent().strip()).isEqualTo(REPORT);
        assertThat(page.querySelectorAll(".jenkins-card").stream()
                .map(DomNode::getTextContent)
                .filter(text -> text.contains(REPORT))
                .toList()).isEmpty();
    }

    @Test
    public void classicBuildPageShowsSummary() throws Exception {
        final HtmlPage page = page(CLASSIC, build.getUrl());

        assertThat(page.querySelectorAll("a.jenkins-details__item[href$='allure/']")).isEmpty();
        assertThat(page.getByXPath("//table//a[@href='allure' and normalize-space(.)='" + REPORT + "']")).hasSize(1);
    }

    @Test
    public void newJobAndBuildPagesHaveNoTrend() throws Exception {
        assertThat(page(NEW_PAGES, project.getUrl()).asXml()).doesNotContain(TREND);
    }

    @Test
    public void newJobPageWithClassicBuildPageShowsTrend() throws Exception {
        assertThat(page(NEW_JOB_PAGE, project.getUrl()).asXml()).contains(TREND);
    }

    @Test
    public void classicJobPageShowsTrend() throws Exception {
        assertThat(page(CLASSIC, project.getUrl()).asXml()).contains(TREND);
    }

    private HtmlPage page(final String user, final String url) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.goTo(url);
        }
    }
}
