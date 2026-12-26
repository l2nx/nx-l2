/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;

/** The type of an NPC is free text in the datapack, so the NPC a script names may be no monster. */
public final class Monsters {
    private Monsters() {}

    /** @param asked the NPC as the kind the service works with, {@code null} when the data make it another one */
    public static <T extends Attackable> T needed(Npc npc, T asked) {
        if (asked == null) {
            throw new IllegalStateException("The NPC " + npc.getId() + " has the type "
                    + npc.getTemplate().getType() + " in the data, the script needs a monster there");
        }
        return asked;
    }
}
