/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.movement.system.MovementSystemProperties;
import java.time.Duration;

/** The script events of the server for a test, with its own beat of the NPCs. */
public final class ScriptEventsFixture {
    public static final Duration STEP_OF_THE_NPCS = Duration.ofMillis(100);

    private ScriptEventsFixture() {}

    public static ScriptEvents events() {
        return new ScriptEvents(new MovementSystemProperties(Duration.ofMillis(50), STEP_OF_THE_NPCS));
    }
}
