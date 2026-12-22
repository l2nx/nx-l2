/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.script.ScriptRegistration;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** What an NPC answers a player at the named step. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestTalkAnswer {
    private final ScriptRegistration on;
    private final QuestTalks talks;
    private final Steps steps;
    private final Runnable finished;

    public void open(String page) {
        on.requirePage(page);
        run(talk -> talk.open(page));
    }

    public void run(Consumer<QuestTalk> handler) {
        finished.run();
        talks.add(steps, handler);
    }
}
