/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * What a reload of the settings needs from outside the process.
 *
 * @param settings the {@code .ini} files by their full path
 * @param dualboxAddresses the whitelist with its host names already resolved
 */
public record ConfigFiles(
        Map<Path, Properties> settings, List<String> chatFilter, Map<String, Integer> dualboxAddresses) {}
