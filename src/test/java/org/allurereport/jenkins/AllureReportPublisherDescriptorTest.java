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

import hudson.tools.InstallSourceProperty;
import hudson.util.FormValidation;
import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;
import org.allurereport.jenkins.config.PropertyConfig;
import org.allurereport.jenkins.tools.AllureCommandlineInstallation;
import org.allurereport.jenkins.tools.AllureManagedInstaller;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.recipes.LocalData;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.allurereport.jenkins.config.ReportStorage.ARTIFACT_MANAGER;
import static org.allurereport.jenkins.config.ReportStorage.LOCAL_ON_CONTROLLER;
import static org.assertj.core.api.Assertions.assertThat;

public class AllureReportPublisherDescriptorTest {

    private static final String FIRST = "First";
    private static final String SECOND = "Second";
    private static final String DEFAULT = "Default";
    private static final String ALLURE = "Allure";
    private static final String XML_CONTENT_TYPE = "application/xml";
    private static final String XML_EXTENSION = ".xml";

    @Rule
    public JenkinsRule jRule = new JenkinsRule();

    @Test
    public void getCommandlineInstallationReturnsNamedInstallation() {
        final AllureReportPublisherDescriptor descriptor = descriptor();
        final AllureCommandlineInstallation first = installation(FIRST);
        final AllureCommandlineInstallation second = installation(SECOND);
        jRule.jenkins.getDescriptorByType(AllureCommandlineInstallation.DescriptorImpl.class)
                .setInstallations(first, second);

        assertThat(descriptor.getCommandlineInstallation(SECOND)).isEqualTo(second);
    }

    @Test
    public void getCommandlineInstallationReturnsNullForBlankAndUnknownNames() {
        final AllureReportPublisherDescriptor descriptor = descriptor();
        jRule.jenkins.getDescriptorByType(AllureCommandlineInstallation.DescriptorImpl.class)
                .setInstallations(installation(DEFAULT));

        assertThat(descriptor.getCommandlineInstallation("")).isNull();
        assertThat(descriptor.getCommandlineInstallation("missing")).isNull();
    }

    @Test
    public void getDefaultCommandlineInstallationReturnsOnlyInstallation() {
        final AllureReportPublisherDescriptor descriptor = descriptor();
        final AllureCommandlineInstallation installation = installation(DEFAULT);
        jRule.jenkins.getDescriptorByType(AllureCommandlineInstallation.DescriptorImpl.class)
                .setInstallations(installation);

        assertThat(descriptor.getDefaultCommandlineInstallation()).isEqualTo(installation);
    }

    @Test
    public void getDefaultCommandlineInstallationReturnsNullWhenMultipleInstallationsExist() {
        final AllureReportPublisherDescriptor descriptor = descriptor();
        jRule.jenkins.getDescriptorByType(AllureCommandlineInstallation.DescriptorImpl.class)
                .setInstallations(installation(FIRST), installation(SECOND));

        assertThat(descriptor.getDefaultCommandlineInstallation()).isNull();
    }

    @Test
    public void reportStorageDefaultsToArtifactManager() {
        assertThat(descriptor().getReportStorage()).isEqualTo(ARTIFACT_MANAGER);
    }

    @Test
    public void localReportStorageSurvivesGlobalConfigRoundtrip() throws Exception {
        descriptor().setReportStorage(LOCAL_ON_CONTROLLER);

        jRule.configRoundtrip();

        assertThat(descriptor().getReportStorage()).isEqualTo(LOCAL_ON_CONTROLLER);
    }

    @Test
    @LocalData
    public void legacyGlobalConfigLoadsWithoutPersistingQuickSetupMonitor() {
        final AllureReportPublisherDescriptor descriptor = descriptor();
        final Path configFile = jRule.jenkins.getRootDir().toPath()
                .resolve("org.allurereport.jenkins.AllureReportPublisher.xml");

        Allure.step("Verify global settings loaded from legacy XML at startup", () -> {
            final String legacyXml = Files.readString(configFile);
            Allure.attachment("Legacy global configuration", XML_CONTENT_TYPE, legacyXml,
                    AttachmentOptions.withFileExtension(XML_EXTENSION));
            assertThat(legacyXml).contains("<quickSetupLock/>");
            assertThat(descriptor.getReportStorage()).isEqualTo(LOCAL_ON_CONTROLLER);
            assertThat(descriptor.getProperties()).containsExactly(
                    new PropertyConfig("allure.issues.tracker.pattern", "https://issues.example.test/%s")
            );
        });

        Allure.step("Run Quick Setup using the monitor after loading legacy XML", () -> {
            assertThat(descriptor.doQuickSetup().kind).isEqualTo(FormValidation.Kind.OK);
            assertThat(descriptor.getCommandlineInstallations())
                    .extracting(AllureCommandlineInstallation::getName).containsExactly(ALLURE);
        });

        Allure.step("Save global settings without the runtime monitor", () -> {
            descriptor.save();
            final String savedXml = Files.readString(configFile);
            Allure.attachment("Saved global configuration", XML_CONTENT_TYPE, savedXml,
                    AttachmentOptions.withFileExtension(XML_EXTENSION));
            assertThat(savedXml).doesNotContain("quickSetupLock");
        });
    }

    @Test
    public void quickSetupCreatesRecommendedUnifiedInstallation() {
        final FormValidation result = descriptor().doQuickSetup();

        assertThat(result.kind).isEqualTo(FormValidation.Kind.OK);
        assertThat(descriptor().getCommandlineInstallations()).singleElement().satisfies(installation -> {
            assertThat(installation.getName()).isEqualTo(ALLURE);
            final InstallSourceProperty source = installation.getProperties().get(InstallSourceProperty.class);
            assertThat(source).isNotNull();
            assertThat(source.installers).singleElement()
                    .isInstanceOfSatisfying(AllureManagedInstaller.class, installer -> {
                        assertThat(installer.isRecommended()).isTrue();
                        assertThat(installer.getVersionPolicy())
                                .isEqualTo(AllureManagedInstaller.VERSION_POLICY_RECOMMENDED);
                    });
        });
    }

    @Test
    public void quickSetupDoesNotDuplicateExistingInstallation() {
        descriptor().doQuickSetup();

        final FormValidation secondResult = descriptor().doQuickSetup();

        assertThat(secondResult.kind).isEqualTo(FormValidation.Kind.OK);
        assertThat(descriptor().getCommandlineInstallations()).hasSize(1);
    }

    private AllureReportPublisherDescriptor descriptor() {
        return jRule.jenkins.getDescriptorByType(AllureReportPublisherDescriptor.class);
    }

    private AllureCommandlineInstallation installation(final String name) {
        return new AllureCommandlineInstallation(name, "/tmp/" + name, JenkinsRule.NO_PROPERTIES);
    }
}
