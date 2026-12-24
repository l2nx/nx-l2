/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.Quest;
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

    @Builder(toBuilder = true)
    private record StepTalk(Steps steps, Predicate<Player> who, Consumer<QuestTalk> handler) {}

    /** What the NPC gives again to who has lost it. */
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
            show(talk, Quest.getAlreadyCompletedMsg(talk.player()));
        }
    }

    private static void show(Talk talk, String html) {
        talk.npc().insertObjectIdAndShowChatWindow(talk.player(), html);
    }
}
