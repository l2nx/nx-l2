/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cache;

import app.l2nx.highfive.config.SettingsOnPages;
import java.util.Map;

/**
 * By their path under the datapack.
 *
 * @param namingSettings as they stand in the files, those that show the value of a setting
 */
record Pages(Map<String, String> shown, Map<String, String> namingSettings) {
    void add(Pages others) {
        shown.putAll(others.shown);
        namingSettings.keySet().removeAll(others.shown.keySet());
        namingSettings.putAll(others.namingSettings);
    }

    void fillSettings() {
        namingSettings.forEach((path, page) -> shown.put(path, SettingsOnPages.fill(page)));
    }
}
