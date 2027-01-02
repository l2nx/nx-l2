/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.boot.settings.ReloadableSettings;
import java.util.List;

/** What a reload of the settings needs from outside the process. */
public record ConfigFiles(List<String> chatFilter, ReloadableSettings.Read settings) {}
