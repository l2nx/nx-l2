/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestTalkTest {
    private static final int GIVER = 1;
    private static final int HELPER = 2;
    private static final int MONSTER = 3;
    private static final int LETTER = 7571;

    @Test
    void talk_shouldSayThereIsNothing_whenNoHandlerFitsTheProgress() {
        try (ScriptPlay play = new ScriptPlay(new Errand())) {
            final Player player = play.player();

            play.talk(player, HELPER);
            play.click(player, GIVER, "start.htm");
            play.talk(player, GIVER);

            assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "start.htm", "noquest.htm");
        }
    }

    @Test
    void talk_shouldSayTheQuestIsDone_whenItIsCompleted() {
        try (ScriptPlay play = new ScriptPlay(new Errand())) {
            final Player player = play.player();
            play.click(player, GIVER, "start.htm");
            play.talk(player, HELPER);

            play.talk(player, GIVER);
            play.click(player, GIVER, "start.htm");

            assertThat(play.pagesOf(player)).containsExactly("start.htm", "alreadycompleted.htm");
        }
    }

    @Test
    void talkAfterwards_shouldAnswerOnlyWhomItIsFor() {
        try (ScriptPlay play = new ScriptPlay(new Farewell())) {
            final Player holder = play.player();
            final Player other = play.player();
            when(holder.getLevel()).thenReturn(20);
            for (Player player : List.of(holder, other)) {
                play.click(player, GIVER, "start.htm");
                play.talk(player, HELPER);
                play.talk(player, GIVER);
            }

            assertThat(play.pagesOf(holder)).containsExactly("start.htm", "farewell.htm");
            assertThat(play.pagesOf(other)).containsExactly("start.htm", "alreadycompleted.htm");
        }
    }

    @Test
    void talk_shouldOfferADailyQuestAgain_whenTheDayHasRestarted() {
        try (ScriptPlay play = new ScriptPlay(new DailyErrand())) {
            final Player player = play.player();
            play.click(player, GIVER, "start.htm");
            play.talk(player, HELPER);

            play.talk(player, GIVER);
            play.click(player, GIVER, "start.htm");
            play.pass(Duration.ofDays(1));
            play.talk(player, GIVER);
            play.click(player, GIVER, "start.htm");
            play.talk(player, GIVER);

            assertThat(play.pagesOf(player))
                    .containsExactly("start.htm", "tomorrow.htm", "offer.htm", "start.htm", "noquest.htm");
        }
    }

    @Test
    void talk_shouldStartTheQuest_whenNobodyIsAsked() {
        try (ScriptPlay play = new ScriptPlay(new Command())) {
            final Player player = play.player();

            play.talk(player, GIVER);
            play.talk(player, GIVER);

            assertThat(play.pagesOf(player)).containsExactly("begun.htm", "go.htm");
        }
    }

    @Test
    void quest_shouldNotBegin_whileTheNpcHasAReason() {
        try (ScriptPlay play = new ScriptPlay(new Guarded())) {
            final Player player = play.player();
            final Npc warden = play.npc(GIVER);
            when(warden.getInstanceId()).thenReturn(Guarded.CLOSED);

            play.talk(player, warden);
            play.click(player, warden, "start.htm");
            when(warden.getInstanceId()).thenReturn(0);
            play.talk(player, warden);
            play.click(player, warden, "start.htm");

            assertThat(play.pagesOf(player)).containsExactly("shut.htm", "shut.htm", "offer.htm", "start.htm");
        }
    }

    @Test
    void talk_shouldOnlySayWhy_whenTheQuestIsClosed() {
        try (ScriptPlay play = new ScriptPlay(new Closed())) {
            final Player player = play.player();

            play.talk(player, GIVER);
            play.talk(player, GIVER);

            assertThat(play.pagesOf(player)).containsExactly("closed.htm", "closed.htm");
            assertThat(WorldLoopExtension.<QuestState>callInPass(() -> player.getQuestState("Closed")))
                    .isNull();
        }
    }

    @Test
    void giveAgain_shouldGiveOneItem_whileItIsOwed() {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Letter(bag))) {
            final Player player = play.player();
            play.startQuest(player, "Letter", 1);
            play.talk(player, GIVER);
            assertThat(bag.content()).as("at another step").isEmpty();

            play.startQuest(player, "Letter", 2);
            play.talk(player, GIVER);
            play.talk(player, GIVER);
            assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));

            play.click(player, GIVER, "hand it in");
            play.talk(player, GIVER);
            assertThat(bag.content()).as("handed in").isEmpty();
            assertThat(play.pagesOf(player)).hasSize(4).containsOnly("go.htm");
        }
    }

    @Test
    void click_shouldOpenThePageOfNothing_whereTheQuestHasNone() {
        try (ScriptPlay play = new ScriptPlay(new Reminder())) {
            final Player player = play.player();
            play.startQuest(player, "Reminder", 1);

            play.click(player, GIVER, "nothing");

            assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        }
    }

    @Test
    void acceptAndShowAgain_shouldStartTheQuestOnce_andOnlyOpenThePageLater() {
        try (ScriptPlay play = new ScriptPlay(new Reminder())) {
            final Player player = play.player();

            play.click(player, GIVER, "begun.htm");
            play.click(player, GIVER, "go on");
            play.click(player, GIVER, "begun.htm");

            assertThat(play.pagesOf(player)).containsExactly("begun.htm", "begun.htm");
            assertThat(play.stepOf(player, "Reminder")).isEqualTo(2);
        }
    }

    @Test
    void define_shouldGiveTheQuestTheTitleOfAnother() {
        try (ScriptPlay _ = new ScriptPlay(new Reminder())) {
            final Quest quest = WorldLoopExtension.callInPass(
                    () -> ScriptManager.getInstance().getScript("Reminder"));

            assertThat(quest.getId()).isEqualTo(1);
            assertThat(quest.getNpcStringId()).isEqualTo(640);
        }
    }

    @Test
    void talk_shouldOfferTheQuestAgain_whenItIsRepeatable() {
        try (ScriptPlay play = new ScriptPlay(new RepeatableErrand())) {
            final Player player = play.player();
            play.click(player, GIVER, "start.htm");
            play.talk(player, HELPER);

            play.talk(player, GIVER);

            assertThat(play.pagesOf(player)).containsExactly("start.htm", "offer.htm");
        }
    }

    @Test
    void talkToHelper_shouldComeBeforeTheOfferAndTheThanks_butNotIntoTheOwnQuest() {
        try (ScriptPlay play = new ScriptPlay(new Favor())) {
            final Player helper = play.player();
            final Player stranger = play.player();
            when(helper.getLevel()).thenReturn(40);

            play.talk(stranger, GIVER);
            play.talk(helper, GIVER);
            play.finishQuest(helper, "Favor");
            play.talk(helper, GIVER);
            play.startQuest(helper, "Favor", 1);
            play.talk(helper, GIVER);

            assertThat(play.pagesOf(stranger)).containsExactly("offer.htm");
            assertThat(play.pagesOf(helper)).containsExactly("help.htm", "help.htm", "go.htm");
        }
    }

    @Test
    void talkToHelperFirst_shouldComeBeforeTheOwnQuest_onlyForWhoHelps() {
        try (ScriptPlay play = new ScriptPlay(new UrgentFavor())) {
            final Player helper = play.player();
            final Player other = play.player();
            when(helper.getLevel()).thenReturn(40);
            for (Player player : List.of(helper, other)) {
                play.startQuest(player, "UrgentFavor", 1);
                play.talk(player, GIVER);
            }

            assertThat(play.pagesOf(helper)).containsExactly("help.htm");
            assertThat(play.pagesOf(other)).containsExactly("go.htm");
        }
    }

    @Test
    void register_shouldFail_whenTwoHandlersAnswerTheSameStep() {
        assertThatThrownBy(() -> new ScriptPlay(new TwoAnswers()))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("two handlers for a talk with the NPC " + HELPER + " at the same step");
    }

    @Test
    void register_shouldFail_whenTheItemsAreNamedTwice() {
        final Script twice = on -> new Quests().define(on, 1).items().items();

        assertThatThrownBy(() -> new ScriptPlay(twice))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("are named twice");
    }

    @Test
    void register_shouldNameEveryRegistration_thatIsNotFinished() {
        assertThatThrownBy(() -> new ScriptPlay(new HalfWritten()))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("the start at the NPC " + GIVER + " is not finished")
                .hasMessageContaining("a talk with the NPC " + HELPER + " is not finished")
                .hasMessageContaining("the link [next.htm] of the NPC " + HELPER + " is not finished")
                .hasMessageContaining("a kill of the NPC [" + MONSTER + "] is not finished");
    }

    private static final class Guarded implements Script {
        private static final int CLOSED = 7;

        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER)
                    .unless((_, npc) -> npc.getInstanceId() == CLOSED ? Refusal.of("shut.htm") : null, "shut.htm")
                    .offer("offer.htm")
                    .accept("start.htm");
        }
    }

    private static final class Errand implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).offer("offer.htm").accept("start.htm");
            quest.talk(HELPER).atStep(1).run(talk -> talk.progress().finish());
        }
    }

    private static final class Farewell implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).offer("offer.htm").accept("start.htm");
            quest.talk(HELPER).atStep(1).run(talk -> talk.progress().finish());
            quest.talkAfterwards(GIVER, player -> player.getLevel() == 20).open("farewell.htm");
        }
    }

    private static final class DailyErrand implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).daily("tomorrow.htm").offer("offer.htm").accept("start.htm");
            quest.talk(HELPER).atStep(1).run(talk -> talk.progress().finish());
        }
    }

    private static final class RepeatableErrand implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).offer("offer.htm").accept("start.htm");
            quest.talk(HELPER).atStep(1).run(talk -> talk.progress().finishRepeatable());
        }
    }

    private static final class Command implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).startAtOnce("begun.htm");
            quest.talk(GIVER).atStep(1).open("go.htm");
        }
    }

    private static final class Closed implements Script {
        @Override
        public void register(ScriptRegistration on) {
            new Quests().define(on, 1).start(GIVER).closed("closed.htm");
        }
    }

    @RequiredArgsConstructor
    private static final class Letter implements Script {
        private static final QuestCounter HANDED_IN = QuestCounter.named("handedIn");

        private final Bag bag;

        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.talk(GIVER).atAnyStep().open("go.htm");
            quest.giveAgain(bag, GIVER, LETTER, progress -> progress.get(HANDED_IN) == 0, 2);
            quest.link(GIVER, "hand it in").atStep(2).run(click -> {
                bag.takeAll(click.player(), LETTER);
                click.progress().set(HANDED_IN, 1);
            });
        }
    }

    private static final class Reminder implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1, 640);
            quest.start(GIVER).offer("offer.htm").acceptAndShowAgain("begun.htm");
            quest.link(GIVER, "nothing").atStep(1).run(QuestClick::openNothingHere);
            quest.link(GIVER, "go on").atStep(1).run(click -> click.progress().advanceTo(2));
        }
    }

    private static final class TwoAnswers implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.talk(HELPER).atStep(1, 2).open("one.htm");
            quest.talk(HELPER).atAnyStep().open("two.htm");
        }
    }

    private static final class HalfWritten implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).offer("offer.htm");
            quest.talk(HELPER).atStep(1);
            quest.link(HELPER, "next.htm").atAnyStep();
            quest.kill(MONSTER).atStep(1).byKiller();
        }
    }

    private static final class Favor implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).offer("offer.htm").accept("start.htm");
            quest.talk(GIVER).atStep(1).open("go.htm");
            quest.talkToHelper(GIVER, player -> player.getLevel() >= 40, talk -> talk.open("help.htm"));
        }
    }

    private static final class UrgentFavor implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.talk(GIVER).atStep(1).open("go.htm");
            quest.talkToHelperFirst(GIVER, player -> player.getLevel() >= 40, talk -> talk.open("help.htm"));
        }
    }
}
