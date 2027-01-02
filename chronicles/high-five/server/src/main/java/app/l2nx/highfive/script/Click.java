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
    private final String input;
    private final ScriptPages pages;

    public Player player() {
        return player;
    }

    public Npc npc() {
        return npc;
    }

    /** @return what the player has typed into the link, apart from its registered text; {@code null} for nothing */
    public String input() {
        return input;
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
        open(page, values, Map.of());
    }

    /**
     * @param values shown as text, whatever they hold
     * @param markup for the places that take tags and links; never holds what a player has chosen or typed
     */
    public void open(String page, Map<String, String> values, Map<String, String> markup) {
        pages.open(player, npc.getObjectId(), page, values, markup);
    }

    /** Another player gets the page, wherever they are; its links belong to no NPC. */
    public void openFor(Player other, String page, Map<String, String> values) {
        pages.open(other, ScriptPages.NO_NPC, page, values);
    }

    /** As {@link #open(String, Map, Map)}, in the window of the community board; its links belong to the NPC. */
    public void openOnBoard(String page, Map<String, String> values, Map<String, String> markup) {
        pages.openOnBoard(player, npc, page, values, markup);
    }
}
