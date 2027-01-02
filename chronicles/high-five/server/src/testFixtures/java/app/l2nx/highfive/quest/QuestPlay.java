/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.model.QuestStates;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * What a test does with a quest that a script may not. Everything else a test asks and does as a script does, by
 * {@link Quests#byName}; a quest whose script does not play comes from {@link Quests#defineAbandonable}. World loop only.
 */
public final class QuestPlay {
    private static final int LAST_NUMBER = 19_999;

    private QuestPlay() {}

    /** As if the character had just entered the game with these rows. What the player had before is gone. */
    public static void openLog(Player player, List<CharacterQuestVariable> rows) {
        QuestStates.KEY.attach(player, new QuestStates(rows));
        QuestLog.open(player);
    }

    /** As if the player had come to this step. What they had of the quest before is gone. */
    public static void startAt(Player player, String quest, int step) {
        final QuestProgress progress = anew(player, quest);
        progress.enter(QuestStage.STARTED, true);
        progress.advanceQuietlyTo(step);
    }

    /** As if the player had completed it for good, long ago. */
    public static void complete(Player player, String quest) {
        anew(player, quest).enter(QuestStage.COMPLETED, true);
    }

    private static QuestProgress anew(Player player, String quest) {
        QuestLog.anew(player, Quests.current().require(quest));
        return Quests.current().byName(player, quest);
    }

    /** 0 for a quest that is completed; only of one the player has. */
    public static int stepOf(Player player, String quest) {
        return Quests.current().byName(player, quest).step();
    }

    /** A value that is no number, or that no script writes; only of a quest the player has. */
    public static void write(Player player, String quest, String name, String value) {
        Quests.current().byName(player, quest).write(name, value);
    }

    /** What the end of the quest takes from the player. */
    public static int[] itemsOf(String quest) {
        return Quests.current().require(quest).getItems();
    }

    /** All the server knows, by number. */
    public static List<Quest> quests() {
        return IntStream.rangeClosed(1, LAST_NUMBER)
                .mapToObj(Quests.current()::find)
                .filter(Objects::nonNull)
                .toList();
    }
}
