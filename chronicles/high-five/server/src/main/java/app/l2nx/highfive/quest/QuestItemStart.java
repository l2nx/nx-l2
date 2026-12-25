/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.ItemOpened;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** A quest of the day that begins when a player opens an item: nobody asks them. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestItemStart {
    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int itemId;
    private final String doneTodayPage;
    private final Runnable finished;

    private Predicate<Player> condition = _ -> true;

    /** {@code null} without a condition. */
    private String refusalPage;

    public QuestItemStart requires(Predicate<Player> condition, String refusalPage) {
        on.requirePage(refusalPage);
        this.condition = condition;
        this.refusalPage = refusalPage;
        return this;
    }

    /**
     * @param startedPage for a player who is on the quest already
     * @param handler runs with the start; opens the page
     */
    public void begin(String startedPage, Consumer<ItemOpened> handler) {
        on.requirePage(startedPage);
        finished.run();
        on.itemOpened(itemId, opened -> {
            final QuestProgress progress = quest.progressOf(opened.player());
            if (progress.isStarted()) {
                opened.open(startedPage);
            } else if (!progress.mayBegin()) {
                opened.open(doneTodayPage);
            } else if (!condition.test(opened.player())) {
                opened.open(refusalPage);
            } else {
                progress.start();
                handler.accept(opened);
            }
        });
    }
}
