/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt.Q00192_SevenSignsSeriesOfDoubt;
import app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage.Q00193_SevenSignsDyingMessage;
import app.l2nx.highfive.scripts.quests.Q00194_SevenSignsMammonsContract.Q00194_SevenSignsMammonsContract;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.scripts.quests.Q00196_SevenSignsSealOfTheEmperor.Q00196_SevenSignsSealOfTheEmperor;
import app.l2nx.highfive.scripts.quests.Q00197_SevenSignsTheSacredBookOfSeal.Q00197_SevenSignsTheSacredBookOfSeal;
import app.l2nx.highfive.scripts.quests.Q00198_SevenSignsEmbryo.Q00198_SevenSignsEmbryo;
import app.l2nx.highfive.scripts.quests.Q00242_PossessorOfAPreciousSoul2.Q00242_PossessorOfAPreciousSoul2;
import app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3.Q00246_PossessorOfAPreciousSoul3;
import app.l2nx.highfive.scripts.quests.Q10292_SevenSignsGirlOfDoubt.Q10292_SevenSignsGirlOfDoubt;
import app.l2nx.highfive.scripts.quests.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom;
import app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence.Q10294_SevenSignsToTheMonasteryOfSilence;
import app.l2nx.highfive.scripts.quests.Q10295_SevenSignsSolinasTomb.Q10295_SevenSignsSolinasTomb;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import lombok.Builder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Who may begin a quest of a chain: the level and the quest before it. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestStartsTest {
    private static final String NOTHING_HERE = "noquest.htm";
    private static final String FIRST_PRECIOUS_SOUL = "Q00241_PossessorOfAPreciousSoul1";
    private static final String SECOND_PRECIOUS_SOUL = "Q00242_PossessorOfAPreciousSoul2";
    private static final String THIRD_PRECIOUS_SOUL = "Q00246_PossessorOfAPreciousSoul3";
    private static final int VIRGIL = 31742;
    private static final int CARADINE = 31740;

    private final Bag bag = new Bag();

    /**
     * @param questBefore {@code null} for the first of a chain
     * @param tooLow the page below the level
     * @param tooEarly the page without the quest before; {@code null} without one
     */
    @Builder(toBuilder = true)
    private record Start(
            Script script, int npc, int level, String questBefore, String tooLow, String tooEarly, String offer) {
        @Override
        public String toString() {
            return script.name();
        }
    }

    static List<Start> starts() {
        final Quests quests = new Quests();
        final Bag bag = new Bag();
        final Spawns spawns = mock(Spawns.class);
        final Casting casting = mock(Casting.class);
        final Scenes scenes = mock(Scenes.class);
        final Movements movements = mock(Movements.class);
        final Speech speech = mock(Speech.class);
        final EvilThoughtsFight fight = mock(EvilThoughtsFight.class);
        final Start atLevel79 = Start.builder().level(79).build();
        final Start atLevel81 = Start.builder().level(81).build();
        return List.of(
                atLevel79.toBuilder()
                        .script(new Q00192_SevenSignsSeriesOfDoubt(quests, bag, scenes, movements, ScriptPlay.timers()))
                        .npc(30676)
                        .tooLow("30676-04.html")
                        .offer("30676-01.htm")
                        .build(),
                atLevel79.toBuilder()
                        .script(new Q00193_SevenSignsDyingMessage(quests, bag, scenes, fight))
                        .npc(30191)
                        .questBefore("Q00192_SevenSignsSeriesOfDoubt")
                        .tooLow("30191-03.html")
                        .tooEarly("30191-03.html")
                        .offer("30191-01.htm")
                        .build(),
                atLevel79.toBuilder()
                        .script(new Q00194_SevenSignsMammonsContract(quests, bag, casting, scenes))
                        .npc(30760)
                        .questBefore("Q00193_SevenSignsDyingMessage")
                        .tooLow("30760-05.html")
                        .tooEarly("30760-05.html")
                        .offer("30760-01.htm")
                        .build(),
                atLevel79.toBuilder()
                        .script(new Q00195_SevenSignsSecretRitualOfThePriests(quests, bag, casting, movements))
                        .npc(31001)
                        .questBefore("Q00194_SevenSignsMammonsContract")
                        .tooLow("31001-02.html")
                        .tooEarly("31001-02.html")
                        .offer("31001-01.htm")
                        .build(),
                atLevel79.toBuilder()
                        .script(new Q00196_SevenSignsSealOfTheEmperor(quests, bag, spawns, speech, ScriptPlay.timers()))
                        .npc(30969)
                        .questBefore("Q00195_SevenSignsSecretRitualOfThePriests")
                        .tooLow("30969-08.html")
                        .tooEarly("30969-08.html")
                        .offer("30969-01.htm")
                        .build(),
                atLevel79.toBuilder()
                        .script(new Q00197_SevenSignsTheSacredBookOfSeal(quests, bag, fight))
                        .npc(32593)
                        .questBefore("Q00196_SevenSignsSealOfTheEmperor")
                        .tooLow("32593-05.html")
                        .tooEarly("32593-05.html")
                        .offer("32593-01.htm")
                        .build(),
                atLevel79.toBuilder()
                        .script(new Q00198_SevenSignsEmbryo(quests, bag, spawns, scenes, speech, fight))
                        .npc(32593)
                        .questBefore("Q00197_SevenSignsTheSacredBookOfSeal")
                        .tooLow("32593-03.html")
                        .tooEarly("32593-03.html")
                        .offer("32593-01.htm")
                        .build(),
                Start.builder()
                        .script(secondPreciousSoul(bag))
                        .npc(VIRGIL)
                        .level(60)
                        .questBefore(FIRST_PRECIOUS_SOUL)
                        .tooLow("31742-00.htm")
                        .tooEarly(NOTHING_HERE)
                        .offer("31742-01.htm")
                        .build(),
                Start.builder()
                        .script(new Q00246_PossessorOfAPreciousSoul3(quests, bag))
                        .npc(CARADINE)
                        .level(65)
                        .questBefore(SECOND_PRECIOUS_SOUL)
                        .tooLow("31740-2.html")
                        .tooEarly("31740-2.html")
                        .offer("31740-1.htm")
                        .build(),
                atLevel81.toBuilder()
                        .script(new Q10292_SevenSignsGirlOfDoubt(quests, bag, spawns, ScriptPlay.timers()))
                        .npc(32593)
                        .questBefore("Q00198_SevenSignsEmbryo")
                        .tooLow("32593-06.htm")
                        .tooEarly("32593-06.htm")
                        .offer("32593-01.htm")
                        .build(),
                atLevel81.toBuilder()
                        .script(new Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom(quests, bag))
                        .npc(32784)
                        .questBefore("Q10292_SevenSignsGirlOfDoubt")
                        .tooLow("32784-11.htm")
                        .tooEarly("32784-11.htm")
                        .offer("32784-01.htm")
                        .build(),
                atLevel81.toBuilder()
                        .script(new Q10294_SevenSignsToTheMonasteryOfSilence(
                                quests, spawns, ScriptPlay.timers(), casting, scenes))
                        .npc(32784)
                        .questBefore("Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom")
                        .tooLow("32784-07.htm")
                        .tooEarly("32784-07.htm")
                        .offer("32784-01.htm")
                        .build(),
                atLevel81.toBuilder()
                        .script(new Q10295_SevenSignsSolinasTomb(quests, bag))
                        .npc(32792)
                        .questBefore("Q10294_SevenSignsToTheMonasteryOfSilence")
                        .tooLow(NOTHING_HERE)
                        .tooEarly(NOTHING_HERE)
                        .offer("32792-01.htm")
                        .build());
    }

    @ParameterizedTest
    @MethodSource("starts")
    void quest_shouldBeOffered_atItsLevel(Start start) {
        try (ScriptPlay play = playAfter(start.questBefore(), start.script())) {
            final Player player = subclass(play);
            if (start.questBefore() != null) {
                play.finishQuest(player, start.questBefore());
            }

            when(player.getLevel()).thenReturn(start.level() - 1);
            play.talk(player, start.npc());
            when(player.getLevel()).thenReturn(start.level());
            play.talk(player, start.npc());

            assertThat(play.pagesOf(player)).containsExactly(start.tooLow(), start.offer());
        }
    }

    static List<Start> startsAfterAnother() {
        return starts().stream().filter(start -> start.questBefore() != null).toList();
    }

    @ParameterizedTest
    @MethodSource("startsAfterAnother")
    void quest_shouldBeOffered_onlyAfterTheQuestBefore(Start start) {
        try (ScriptPlay play = playAfter(start.questBefore(), start.script())) {
            final Player player = subclass(play);
            when(player.getLevel()).thenReturn(start.level());

            play.talk(player, start.npc());
            play.finishQuest(player, start.questBefore());
            play.talk(player, start.npc());

            assertThat(play.pagesOf(player)).containsExactly(start.tooEarly(), start.offer());
        }
    }

    @Test
    void virgil_shouldOfferNothing_toABaseClass() {
        try (ScriptPlay play = playAfter(FIRST_PRECIOUS_SOUL, secondPreciousSoul(bag))) {
            final Player player = baseClass(play);
            when(player.getLevel()).thenReturn(60);
            play.finishQuest(player, FIRST_PRECIOUS_SOUL);

            play.talk(player, VIRGIL);
            play.click(player, VIRGIL, "31742-02.html");

            assertThat(play.pagesOf(player)).containsExactly("31742-00.htm", "31742-00.htm");
            assertThat(isStarted(player, SECOND_PRECIOUS_SOUL)).isFalse();
        }
    }

    @Test
    void caradine_shouldRefuseTheYes_ofABaseClass() {
        try (ScriptPlay play =
                playAfter(SECOND_PRECIOUS_SOUL, new Q00246_PossessorOfAPreciousSoul3(new Quests(), bag))) {
            final Player player = baseClass(play);
            when(player.getLevel()).thenReturn(65);
            play.finishQuest(player, SECOND_PRECIOUS_SOUL);

            play.talk(player, CARADINE);
            play.click(player, CARADINE, "31740-4.html");
            assertThat(isStarted(player, THIRD_PRECIOUS_SOUL)).isFalse();
            WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
            play.click(player, CARADINE, "31740-4.html");

            assertThat(play.pagesOf(player)).containsExactly("31740-1.htm", "no_sub.html", "31740-4.html");
            assertThat(isStarted(player, THIRD_PRECIOUS_SOUL)).isTrue();
        }
    }

    private static Script secondPreciousSoul(Bag bag) {
        return new Q00242_PossessorOfAPreciousSoul2(
                new Quests(), bag, mock(Spawns.class), ScriptPlay.timers(), mock(Death.class), mock(Casting.class));
    }

    /** For the quests that ask for a subclass; the others do not mind. */
    private static Player subclass(ScriptPlay play) {
        return player(play, 1);
    }

    private static Player baseClass(ScriptPlay play) {
        return player(play, 0);
    }

    private static Player player(ScriptPlay play, int classIndex) {
        final Player player = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, classIndex));
        return player;
    }

    /** @param questBefore a plain quest of this name stands for it; {@code null} for none */
    private static ScriptPlay playAfter(String questBefore, Script script) {
        final ScriptPlay play = new ScriptPlay(script);
        if (questBefore != null) {
            final int id = Integer.parseInt(questBefore.substring(1, questBefore.indexOf('_')));
            WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(id, questBefore)));
        }
        return play;
    }

    private static boolean isStarted(Player player, String quest) {
        return WorldLoopExtension.<Boolean>callInPass(() -> {
            final var state = QuestLog.stateOf(player, quest);
            return (state != null) && state.isStarted();
        });
    }
}
