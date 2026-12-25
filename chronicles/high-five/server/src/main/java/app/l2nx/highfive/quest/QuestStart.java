/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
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
    /** Each answers {@code null} to who meets it. */
    private final List<BiFunction<Player, Npc, Refusal>> requirements = new ArrayList<>();

    private final List<Requirement> requirementsToAccept = new ArrayList<>();
    private Predicate<Player> knownTo = _ -> true;
    private Function<Player, String> offerPage;
    private boolean startsAtOnce;
    /** {@code null} for a quest that is not daily. */
    private String doneTodayPage;

    @Builder(toBuilder = true)
    private record Requirement(Predicate<Click> condition, String refusalPage) {}

    /** For any other player the NPC has nothing here: the quest follows another one and is not spoken of before. */
    public QuestStart onlyFor(Predicate<Player> condition) {
        knownTo = knownTo.and(condition);
        return this;
    }

    /** @param refusalPage for a player who does not meet it; of several the first unmet one answers */
    public QuestStart requires(Predicate<Player> condition, String refusalPage) {
        on.requirePage(refusalPage);
        final Refusal refusal = Refusal.of(refusalPage);
        requirements.add((player, _) -> condition.test(player) ? null : refusal);
        return this;
    }

    /**
     * As {@link #requires}, for a condition that hangs on the NPC, or a page that names somebody.
     *
     * @param refusal {@code null} for a player who may begin
     * @param pages all it may open
     */
    public QuestStart unless(BiFunction<Player, Npc, Refusal> refusal, String... pages) {
        for (String page : pages) {
            on.requirePage(page);
        }
        requirements.add(refusal);
        return this;
    }

    /**
     * The quest can be done once a day, from 6:30 on.
     *
     * @param doneTodayPage for a player who has done it since then
     */
    public QuestStart daily(String doneTodayPage) {
        on.requirePage(doneTodayPage);
        quest.repeatDaily();
        this.doneTodayPage = doneTodayPage;
        return this;
    }

    public Offer offer(String page) {
        on.requirePage(page);
        return offer(_ -> page);
    }

    /** @param page depends on the player */
    public Offer offer(Function<Player, String> page) {
        offerPage = page;
        return new Offer();
    }

    /** The talk itself starts the quest and opens the page: nobody is asked. */
    public void startAtOnce(String page) {
        on.requirePage(page);
        offerPage = _ -> page;
        startsAtOnce = true;
        finished.run();
    }

    /** The quest can no longer be begun: the NPC only says why. */
    public void closed(String page) {
        on.requirePage(page);
        offerPage = _ -> page;
        finished.run();
    }

    /** What the offer page leads to. */
    public final class Offer {
        private Offer() {}

        /** Everybody reads the offer; who does not meet this gets the refusal in answer to their yes. */
        public Offer requires(Predicate<Click> condition, String refusalPage) {
            on.requirePage(refusalPage);
            requirementsToAccept.add(new Requirement(condition, refusalPage));
            return this;
        }

        /** The pages a player reads between the offer and the answer, each opened by a link of its name. */
        public Offer pages(String... pages) {
            for (String page : pages) {
                on.requirePage(page);
                on.npc(npcId).link(page, click -> whenOffered(click, () -> click.open(page)));
            }
            return this;
        }

        /** A link between the offer and the answer that is not named after its page. */
        public Offer link(String event, Function<Player, String> page) {
            on.npc(npcId).link(event, click -> whenOffered(click, () -> click.open(page.apply(click.player()))));
            return this;
        }

        /** The link of this name starts the quest and opens the page of this name. */
        public void accept(String page) {
            on.requirePage(page);
            accept(page, click -> click.open(page));
        }

        /** As {@link #accept(String)}; a page of a later step has the same link, and there it only opens the page. */
        public void acceptAndShowAgain(String page) {
            on.requirePage(page);
            finished.run();
            on.npc(npcId).link(page, click -> {
                if (quest.progressOf(click.player()).isStarted()) {
                    click.open(page);
                } else {
                    begin(click, begun -> begun.open(page));
                }
            });
        }

        /** The link starts the quest and runs the code, if the player still meets the requirements. */
        public void accept(String event, Consumer<QuestClick> handler) {
            finished.run();
            on.npc(npcId).link(event, click -> begin(click, handler));
        }

        private void begin(Click click, Consumer<QuestClick> handler) {
            whenOffered(
                    click,
                    () -> requirementsToAccept.stream()
                            .filter(requirement -> !requirement.condition().test(click))
                            .map(Requirement::refusalPage)
                            .findFirst()
                            .ifPresentOrElse(click::open, () -> {
                                final QuestProgress progress = quest.progressOf(click.player());
                                progress.start();
                                handler.accept(new QuestClick(click, progress));
                            }));
        }
    }

    /** @return {@code false} when the quest has no page of its own for that */
    boolean showDoneToday(Talk talk) {
        if (doneTodayPage != null) {
            talk.open(doneTodayPage);
        }
        return doneTodayPage != null;
    }

    boolean isKnownTo(Player player) {
        return knownTo.test(player);
    }

    void offerTo(Talk talk) {
        refusalFor(talk.player(), talk.npc())
                .ifPresentOrElse(refusal -> talk.open(refusal.page(), refusal.values()), () -> {
                    if (startsAtOnce) {
                        quest.progressOf(talk.player()).start();
                    }
                    talk.open(offerPage.apply(talk.player()));
                });
    }

    private void whenOffered(Click click, Runnable action) {
        if (isKnownTo(click.player()) && quest.progressOf(click.player()).mayBegin()) {
            refusalFor(click.player(), click.npc())
                    .ifPresentOrElse(refusal -> click.open(refusal.page(), refusal.values()), action);
        }
    }

    private Optional<Refusal> refusalFor(Player player, Npc npc) {
        return requirements.stream()
                .map(requirement -> requirement.apply(player, npc))
                .filter(Objects::nonNull)
                .findFirst();
    }
}
