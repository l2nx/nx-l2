/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** Nothing hurts a player who has to watch a scene. Whatever else protects them, as a game master, stays when it ends. */
public final class SceneProtection {
    private static final ComponentKey<Watching> WATCHING = ComponentKey.of(Watching.class);

    private SceneProtection() {}

    private record Watching() {}

    public static void begin(Player player) {
        WATCHING.attach(player, new Watching());
    }

    public static void end(Player player) {
        WATCHING.detach(player);
    }

    public static boolean isOn(Player player) {
        return WATCHING.get(player) != null;
    }
}
