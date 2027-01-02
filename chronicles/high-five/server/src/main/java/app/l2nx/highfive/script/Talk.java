/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class Talk {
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
    public static void showNothingHere(Player player, Npc npc) {
        npc.insertObjectIdAndShowChatWindow(player, HtmCache.getInstance().getHtm(player, "data/html/noquest.htm"));
    }

    /** As {@link #showNothingHere}. */
    public void openNothingHere() {
        showNothingHere(player, npc);
    }

    /** The page of an NPC that has none of its own. */
    public void openNothingToSay() {
        npc.insertObjectIdAndShowChatWindow(player, HtmCache.getInstance().getHtm(player, "data/html/npcdefault.htm"));
    }

    public void open(String page) {
        open(page, Map.of());
    }

    /** @param values for the places of the page, by name without the percent signs: {@code clanName} for %clanName% */
    public void open(String page, Map<String, String> values) {
        pages.open(player, npc, page, values);
    }
}
