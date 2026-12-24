/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Click;
import java.util.Map;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A player at the right step followed a link of the quest. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestClick {
    private final Click click;
    private final QuestProgress progress;

    public Player player() {
        return click.player();
    }

    public Npc npc() {
        return click.npc();
    }

    public QuestProgress progress() {
        return progress;
    }

    /** The page of an NPC that has nothing for the player. */
    public void openNothingHere() {
        click.openNothingHere();
    }

    public void open(String page) {
        click.open(page);
    }

    /** @param values by the names that stand between percent signs in the page */
    public void open(String page, Map<String, String> values) {
        click.open(page, values);
    }
}
