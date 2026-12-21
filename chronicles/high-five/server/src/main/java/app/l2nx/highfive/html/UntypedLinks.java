/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;

/** The old way of a link, by its text, for the action types no {@link DialogActionHandler} runs yet. */
public interface UntypedLinks {
    /** @return whether the client builds this link itself, so no page ever offers it */
    boolean isBuiltByClient(String link);

    /** @param npc the NPC whose page offered the link; {@code null} for a page of no NPC */
    void follow(Player player, Npc npc, String link);

    void refused(Player player, String link);
}
