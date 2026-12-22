/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestStart {
    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int npcId;
    private final Runnable finished;
    private final List<Requirement> requirements = new ArrayList<>();
    private String offerPage;

    @Builder(toBuilder = true)
    private record Requirement(Predicate<Player> condition, String refusalPage) {}

    /** @param refusalPage for a player who does not meet it; of several the first unmet one answers */
    public QuestStart requires(Predicate<Player> condition, String refusalPage) {
        on.requirePage(refusalPage);
        requirements.add(new Requirement(condition, refusalPage));
        return this;
    }

    public Offer offer(String page) {
        on.requirePage(page);
        offerPage = page;
        return new Offer();
    }

    /** What the offer page leads to. */
    public final class Offer {
        private Offer() {}

        /** The pages a player reads between the offer and the answer, each opened by a link of its name. */
        public Offer pages(String... pages) {
            for (String page : pages) {
                on.requirePage(page);
                on.npc(npcId).link(page, click -> whenOffered(click, () -> click.open(page)));
            }
            return this;
        }

        /** The link of this name starts the quest and opens the page of this name. */
        public void accept(String page) {
            on.requirePage(page);
            accept(page, click -> click.open(page));
        }

        /** The link starts the quest and runs the code, if the player still meets the requirements. */
        public void accept(String event, Consumer<QuestClick> handler) {
            finished.run();
            on.npc(npcId)
                    .link(
                            event,
                            click -> whenOffered(click, () -> {
                                final QuestProgress progress = quest.progressOf(click.player());
                                progress.start();
                                handler.accept(new QuestClick(click, progress));
                            }));
        }
    }

    void offerTo(Talk talk) {
        talk.open(refusalFor(talk.player()).orElse(offerPage));
    }

    private void whenOffered(Click click, Runnable action) {
        final QuestProgress progress = quest.progressOf(click.player());
        if (!progress.isStarted() && !progress.isCompleted()) {
            refusalFor(click.player()).ifPresentOrElse(click::open, action);
        }
    }

    private Optional<String> refusalFor(Player player) {
        return requirements.stream()
                .filter(requirement -> !requirement.condition().test(player))
                .map(Requirement::refusalPage)
                .findFirst();
    }
}
