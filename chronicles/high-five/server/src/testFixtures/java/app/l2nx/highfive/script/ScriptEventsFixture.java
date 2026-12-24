/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import java.time.Duration;

/** The script events of the server for a test, with its own beat of the NPCs. */
public final class ScriptEventsFixture {
    public static final Duration STEP_OF_THE_NPCS = Duration.ofMillis(100);

    private ScriptEventsFixture() {}

    public static ScriptEvents events() {
        return new ScriptEvents(() -> STEP_OF_THE_NPCS);
    }
}
