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

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarFile;

/**
 * Supplies the built plugin's mandatory dependencies and each scenario's explicit plugins.
 */
final class PluginDependencies {

    private PluginDependencies() {
    }

    static String pluginsFile(final Path pluginArtifact, final List<String> scenarioPlugins) throws IOException {
        final List<String> plugins = new ArrayList<>();
        try (JarFile hpi = new JarFile(pluginArtifact.toFile())) {
            final var manifest = hpi.getManifest();
            if (manifest == null) {
                throw new IOException("Plugin artifact has no manifest: " + pluginArtifact);
            }
            final String dependencies = manifest.getMainAttributes().getValue("Plugin-Dependencies");
            if (dependencies != null && !dependencies.isBlank()) {
                for (String dependency : dependencies.split(",")) {
                    final String[] parts = dependency.trim().split(";");
                    final boolean optional = Arrays.stream(parts).skip(1)
                            .map(String::trim)
                            .anyMatch("resolution:=optional"::equals);
                    if (!optional) {
                        plugins.add(parts[0].trim());
                    }
                }
            }
        }
        plugins.addAll(scenarioPlugins);
        return String.join(System.lineSeparator(), plugins) + System.lineSeparator();
    }
}
