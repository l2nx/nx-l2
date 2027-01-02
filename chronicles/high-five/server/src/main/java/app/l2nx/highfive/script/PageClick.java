/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Player;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A player followed a link of the script on a page of no NPC; the pages it opens belong to none either. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class PageClick {
    private final Player player;
    private final ScriptPages pages;

    public Player player() {
        return player;
    }

    public void open(String page) {
        open(page, Map.of());
    }

    /** As {@link Click#open(String, Map)}. */
    public void open(String page, Map<String, String> values) {
        open(page, values, Map.of());
    }

    /** As {@link Click#open(String, Map, Map)}. */
    public void open(String page, Map<String, String> values, Map<String, String> markup) {
        pages.open(player, ScriptPages.NO_NPC, page, values, markup);
    }

    /** As {@link Click#openFor}. */
    public void openFor(Player other, String page, Map<String, String> values) {
        pages.open(other, ScriptPages.NO_NPC, page, values);
    }
}
