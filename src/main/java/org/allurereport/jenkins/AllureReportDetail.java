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

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Action;
import hudson.model.Run;
import jenkins.model.details.Detail;
import jenkins.model.details.DetailFactory;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.Stapler;
import org.kohsuke.stapler.StaplerRequest2;

import java.util.ArrayList;
import java.util.List;

/**
 * The link to the Allure report of a build in the details of the new build page. The classic build page shows it in
 * the {@code summary.jelly} of the {@link AllureReportBuildAction} (or of the {@link AllureBuildAction} of older
 * builds).
 */
@Restricted(NoExternalUse.class)
public class AllureReportDetail extends Detail {

    private static final String SLASH = "/";

    private final Action action;

    AllureReportDetail(final Run<?, ?> run, final Action action) {
        super(run);
        this.action = action;
    }

    @Override
    public String getIconClassName() {
        return AllureReportPlugin.getCompactIconFilename();
    }

    @Override
    public String getDisplayName() {
        return action.getDisplayName();
    }

    @Override
    public String getLink() {
        final StaplerRequest2 req = Stapler.getCurrentRequest2();
        final String contextPath = req != null ? req.getContextPath() : "";
        return contextPath + SLASH + ((Run<?, ?>) getObject()).getUrl() + action.getUrlName() + SLASH;
    }

    @Extension
    public static final class Factory extends DetailFactory<Run> {
        @Override
        public Class<Run> type() {
            return Run.class;
        }

        @NonNull
        @Override
        public List<? extends Detail> createFor(@NonNull final Run target) {
            final Run<?, ?> run = target;
            final List<AllureReportDetail> details = new ArrayList<>();
            for (Action action : run.getActions(AllureReportBuildAction.class)) {
                details.add(new AllureReportDetail(run, action));
            }
            for (Action action : run.getActions(AllureBuildAction.class)) {
                details.add(new AllureReportDetail(run, action));
            }
            return details;
        }
    }
}
