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
package org.allurereport.jenkins.compat;

import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PluginDependenciesTest {

    @TempDir
    Path tempDir;

    @ParameterizedTest
    @ValueSource(strings = {"2.30.1.84-291.v9f17b_21896e2", "2.30.1.85.2-304.v4b_5b_62e59a_a_7"})
    @Description("Uses the HPI's current or upgraded dependency version, unfolds manifest lines, "
            + "and keeps optional Matrix and Pipeline plugins out of the minimal installation.")
    void shouldFollowRequiredVersionsInFoldedManifest(final String version) throws IOException {
        final Path hpi = writeHpi("""
                Manifest-Version: 1.0
                Plugin-Dependencies: bouncycastle-api:%s,commons-lang3-
                 api:3.20.0-109.ve43756e2d2b_4,matrix-project:905.vcc6831e8760a_;
                 resolution:=optional,workflow-step-api:724.v538c2362b_dfb_;
                 resolution:=optional

                """.formatted(version));

        final String plugins = PluginDependencies.pluginsFile(hpi, List.of());

        Allure.addAttachment("Generated plugins.txt", "text/plain", plugins, ".txt");
        assertEquals(List.of("bouncycastle-api:" + version, "commons-lang3-api:3.20.0-109.ve43756e2d2b_4"),
                plugins.lines().toList());
    }

    @Test
    @Description("Keeps explicit Matrix and S3 scenario versions while excluding an unselected optional plugin.")
    void shouldPreserveExplicitScenarioPlugins() throws IOException {
        final Path hpi = writeHpi("""
                Manifest-Version: 1.0
                Plugin-Dependencies: bouncycastle-api:2.30.1.85.2-304.v4b_5b_62e59a_a_7,
                 matrix-project:900;resolution:=optional,job-dsl:1.93;resolution:=optional

                """);

        final String plugins = PluginDependencies.pluginsFile(hpi, List.of(
                "matrix-project:905.vcc6831e8760a_", "artifact-manager-s3:962.v15f7000205fa_"));

        Allure.addAttachment("Generated plugins.txt", "text/plain", plugins, ".txt");
        assertEquals(List.of("bouncycastle-api:2.30.1.85.2-304.v4b_5b_62e59a_a_7",
                "matrix-project:905.vcc6831e8760a_", "artifact-manager-s3:962.v15f7000205fa_"),
                plugins.lines().toList());
    }

    @Test
    @Description("Accepts a valid HPI without plugin dependencies and retains the scenario's selected plugins.")
    void shouldSupportManifestWithoutDependencies() throws IOException {
        final Path hpi = writeHpi("Manifest-Version: 1.0\n\n");

        final String plugins = PluginDependencies.pluginsFile(hpi, List.of("artifact-manager-s3:962.v15f7000205fa_"));

        assertEquals(List.of("artifact-manager-s3:962.v15f7000205fa_"), plugins.lines().toList());
    }

    @Test
    @Description("Rejects an artifact without a manifest before attempting to start Jenkins with missing dependencies.")
    void shouldRejectArtifactWithoutManifest() throws IOException {
        final Path hpi = tempDir.resolve("invalid.hpi");
        try (JarOutputStream archive = new JarOutputStream(Files.newOutputStream(hpi))) {
            archive.putNextEntry(new JarEntry("placeholder"));
            archive.closeEntry();
        }

        final IOException error = assertThrows(IOException.class,
                () -> PluginDependencies.pluginsFile(hpi, List.of()));

        assertEquals("Plugin artifact has no manifest: " + hpi, error.getMessage());
    }

    private Path writeHpi(final String manifest) throws IOException {
        final Path hpi = tempDir.resolve("allure.hpi");
        try (JarOutputStream archive = new JarOutputStream(Files.newOutputStream(hpi))) {
            archive.putNextEntry(new JarEntry("META-INF/MANIFEST.MF"));
            archive.write(manifest.replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8));
            archive.closeEntry();
        }
        Allure.addAttachment("HPI manifest", "text/plain", manifest, ".mf");
        return hpi;
    }
}
