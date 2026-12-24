/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config.custom;

import app.l2nx.highfive.config.ConfigReader;

/** Whether players may switch off the experience they gain. */
public class ExperienceCommandConfig {
    private static final String EXPERIENCE_COMMAND_CONFIG_FILE = "./config/Custom/ExperienceCommand.ini";

    public static boolean ENABLE_EXPERIENCE_COMMAND;

    public static void load() {
        final ConfigReader config = new ConfigReader(EXPERIENCE_COMMAND_CONFIG_FILE);
        ENABLE_EXPERIENCE_COMMAND = config.getBoolean("EnableExperienceCommand", false);
    }
}
