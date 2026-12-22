/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.script.ScriptRegistration;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** What links do for a player at their step; for any other player they do nothing. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestLinkAnswer {
    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int npcId;
    private final String[] events;
    private final Steps steps;
    private final Runnable finished;

    /** Opens the page the link is named after. */
    public void open() {
        for (String event : events) {
            on.requirePage(event);
            follow(event, click -> click.open(event));
        }
    }

    public void run(Consumer<QuestClick> handler) {
        for (String event : events) {
            follow(event, handler);
        }
    }

    private void follow(String event, Consumer<QuestClick> handler) {
        finished.run();
        on.npc(npcId).link(event, click -> {
            final QuestProgress progress = quest.progressOf(click.player());
            if (steps.include(progress)) {
                handler.accept(new QuestClick(click, progress));
            }
        });
    }
}
