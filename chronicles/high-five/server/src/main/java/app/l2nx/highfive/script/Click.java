/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A player followed a link of the script on the page of an NPC. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class Click {
    private final Player player;
    private final Npc npc;
    private final ScriptPages pages;

    public Player player() {
        return player;
    }

    public Npc npc() {
        return npc;
    }

    /** The page of an NPC that has nothing for the player. */
    public void openNothingHere() {
        npc.insertObjectIdAndShowChatWindow(player, Quest.getNoQuestMsg(player));
    }

    public void open(String page) {
        open(page, Map.of());
    }

    /** @param values for the places of the page, by name without the percent signs: {@code clanName} for %clanName% */
    public void open(String page, Map<String, String> values) {
        pages.open(player, npc, page, values);
    }
}
