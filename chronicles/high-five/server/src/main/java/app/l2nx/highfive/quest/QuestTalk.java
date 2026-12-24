/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Talk;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A player at the named step asked an NPC about the quest. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestTalk {
    private final Talk talk;
    private final QuestProgress progress;

    public Player player() {
        return talk.player();
    }

    public Npc npc() {
        return talk.npc();
    }

    public QuestProgress progress() {
        return progress;
    }

    /** The page of an NPC that has nothing for the player. */
    public void openNothingHere() {
        QuestTalks.showNothingHere(talk);
    }

    public void open(String page) {
        talk.open(page);
    }
}
