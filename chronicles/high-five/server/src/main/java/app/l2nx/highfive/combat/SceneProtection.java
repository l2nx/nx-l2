/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Playable;

/** Nothing hurts a player who has to watch a scene, or their summon. Whatever else protects them, as a game master, stays when it ends. */
public final class SceneProtection {
    private static final ComponentKey<Watching> WATCHING = ComponentKey.of(Watching.class);

    private SceneProtection() {}

    private record Watching() {}

    public static void begin(Playable playable) {
        WATCHING.attach(playable, new Watching());
    }

    public static void end(Playable playable) {
        WATCHING.detach(playable);
    }

    public static boolean isOn(Playable playable) {
        return WATCHING.get(playable) != null;
    }
}
