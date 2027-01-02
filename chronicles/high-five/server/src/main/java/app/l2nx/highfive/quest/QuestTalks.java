/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class QuestTalks {
    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int npcId;
    private final List<StepTalk> talks = new ArrayList<>();
    private final List<Gift> gifts = new ArrayList<>();

    /** {@code null} when the quest does not start here. */
    private QuestStart start;

    /** {@code null} when nobody helps here. */
    private Helpers helpers;

    @Builder(toBuilder = true)
    private record Helpers(Predicate<Player> who, Consumer<Talk> handler) {}

    @Builder(toBuilder = true)
    private record StepTalk(Steps steps, Predicate<Player> who, Consumer<QuestTalk> handler) {}

    @Builder(toBuilder = true)
    private record Gift(Items items, int itemId, Steps steps, Predicate<QuestProgress> owed) {}

    void startWith(QuestStart start) {
        if (this.start != null) {
            on.mistake("two starts at the NPC " + npcId);
        }
        this.start = start;
    }

    void add(Steps steps, Predicate<Player> who, Consumer<QuestTalk> handler) {
        if (talks.stream().anyMatch(talk -> talk.steps().overlap(steps))) {
            on.mistake("two handlers for a talk with the NPC " + npcId + " at the same step");
        }
        talks.add(StepTalk.builder().steps(steps).who(who).handler(handler).build());
    }

    void addHelpers(Predicate<Player> who, Consumer<Talk> handler) {
        if (helpers != null) {
            on.mistake("two talks to a helper at the NPC " + npcId);
        }
        helpers = Helpers.builder().who(who).handler(handler).build();
    }

    void giveAgain(Items items, int itemId, Steps steps, Predicate<QuestProgress> owed) {
        gifts.add(Gift.builder()
                .items(items)
                .itemId(itemId)
                .steps(steps)
                .owed(owed)
                .build());
    }

    void answer(Talk talk) {
        final QuestProgress progress = quest.progressOf(talk.player());
        if ((helpers != null) && helpers.who().test(talk.player())) {
            helpers.handler().accept(talk);
            return;
        }

        gifts.stream()
                .filter(gift -> gift.steps().include(progress)
                        && gift.owed().test(progress)
                        && !gift.items().owns(talk.player(), gift.itemId()))
                .forEach(gift -> gift.items().give(talk.player(), gift.itemId(), 1));
        if (!progress.mayBegin()) {
            talks.stream()
                    .filter(step -> step.steps().include(progress) && step.who().test(talk.player()))
                    .findFirst()
                    .ifPresentOrElse(
                            step -> step.handler().accept(new QuestTalk(talk, progress)),
                            () -> showDefault(talk, progress));
        } else if ((start != null) && start.isKnownTo(talk.player())) {
            start.offerTo(talk);
        } else {
            talk.openNothingHere();
        }
    }

    private void showDefault(Talk talk, QuestProgress progress) {
        if (progress.isStarted() || (start == null)) {
            talk.openNothingHere();
        } else if (!start.showDoneToday(talk)) {
            showAlreadyCompleted(talk);
        }
    }

    private static void showAlreadyCompleted(Talk talk) {
        final Player player = talk.player();
        talk.npc()
                .insertObjectIdAndShowChatWindow(
                        player, HtmCache.getInstance().getHtm(player, "data/html/alreadycompleted.htm"));
    }
}
