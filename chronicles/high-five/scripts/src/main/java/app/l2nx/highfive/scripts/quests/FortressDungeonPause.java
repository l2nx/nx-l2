/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import java.time.Duration;

/** After a run the dungeon under a fortress is closed for everybody, whoever was in it. */
public final class FortressDungeonPause {
    static final Duration LENGTH = Duration.ofHours(4);

    private FortressDungeonPause() {}

    public static void begin(int templateId) {
        GlobalVariablesManager.getInstance().set(nameOf(templateId), ClockBridge.wallMillis() + LENGTH.toMillis());
    }

    public static boolean isOn(int templateId) {
        return GlobalVariablesManager.getInstance().getLong(nameOf(templateId), 0) > ClockBridge.wallMillis();
    }

    private static String nameOf(int templateId) {
        return "FortressDungeon " + templateId;
    }
}
