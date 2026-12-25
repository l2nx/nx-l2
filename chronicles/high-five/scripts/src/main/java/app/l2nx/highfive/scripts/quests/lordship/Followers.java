/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.lordship;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestSubject;
import app.l2nx.highfive.quest.Quests;
import java.util.List;
import java.util.stream.IntStream;

/** So many different members of the clan have to do an errand for their lord, in a quest of their own. */
public final class Followers {
    private final Class<?> questOfLord;
    private final List<QuestSubject> places;

    public Followers(Class<?> questOfLord, int needed) {
        this.questOfLord = questOfLord;
        places = IntStream.rangeClosed(1, needed)
                .mapToObj(place -> QuestSubject.named("follower" + place))
                .toList();
    }

    public boolean areAllReady(QuestProgress ofTheLord) {
        return places.stream().allMatch(ofTheLord::knows);
    }

    /**
     * Counts this one, once, for a lord who is in the game and waits at one of the steps.
     *
     * @return the quest of the lord, {@code null} when nobody was counted
     */
    public QuestProgress count(Quests quests, Player follower, int step, int... more) {
        final Clan clan = follower.getClan();
        final Player lord = clan == null ? null : clan.getLeaderPlayer();
        if (quests.ofCompanion(follower, lord, questOfLord) == null) {
            return null;
        }

        final QuestProgress progress = quests.of(lord, questOfLord);
        if (!progress.isAtStep(step, more)
                || places.stream().anyMatch(place -> progress.isAbout(place, follower.getCharacterId()))) {
            return null;
        }

        for (QuestSubject place : places) {
            if (!progress.knows(place)) {
                progress.remember(place, follower.getCharacterId());
                return progress;
            }
        }
        return null;
    }
}
