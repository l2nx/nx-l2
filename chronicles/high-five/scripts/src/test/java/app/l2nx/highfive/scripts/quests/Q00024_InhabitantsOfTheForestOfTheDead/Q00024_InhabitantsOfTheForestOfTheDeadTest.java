/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00024_InhabitantsOfTheForestOfTheDead;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00024_InhabitantsOfTheForestOfTheDeadTest {
    private static final String NAME = "Q00024_InhabitantsOfTheForestOfTheDead";
    private static final int DORIAN = 31389;
    private static final int VAMPIRE_DORIAN = 25332;
    private static final int WIZARD = 31522;
    private static final int TOMBSTONE = 31531;
    private static final int MAID = 31532;
    private static final int BONE_SNATCHER = 21557;
    private static final int LETTER = 7065;
    private static final int HAIRPIN = 7148;
    private static final int DOLL = 7151;
    private static final int BOUQUET = 7152;
    private static final int CROSS = 7153;
    private static final int BROKEN_CROSS = 7154;
    private static final int TOTEM = 7156;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Speech speech = mock(Speech.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00024_InhabitantsOfTheForestOfTheDead(quests, bag, speech));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void flowers_shouldBeLaidOnce_andTheCrossGivenOnce() {
        play.startQuest(player, NAME, 1);
        play.talk(player, TOMBSTONE);
        verify(player).tell(new SoundPlayed("AmbSound.d_wind_loop_02"));
        play.click(player, TOMBSTONE, "31531-02.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        bag.with(BOUQUET, 1);

        play.click(player, TOMBSTONE, "31531-02.html");
        play.click(player, TOMBSTONE, "31531-02.html");
        assertThat(bag.content()).isEmpty();
        play.click(player, DORIAN, "31389-13.html");
        play.click(player, DORIAN, "31389-13.html");

        assertThat(bag.content()).isEqualTo(Map.of(CROSS, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
    }

    @Test
    void vampire_shouldBreakTheCrossOnce_ofWhoComesIntoHisView() {
        play.startQuest(player, NAME, 3);
        bag.with(CROSS, 1);
        final Npc vampire = play.npc(VAMPIRE_DORIAN);

        sees(vampire, player);
        sees(vampire, player);

        assertThat(bag.content()).isEqualTo(Map.of(BROKEN_CROSS, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        verify(speech).say(vampire, NpcStringId.THAT_SIGN);
    }

    @Test
    void vampire_shouldLeadOn_whoHasLostTheCross() {
        play.startQuest(player, NAME, 3);

        sees(play.npc(VAMPIRE_DORIAN), player);

        assertThat(bag.content()).isEqualTo(Map.of(BROKEN_CROSS, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4})
    void vampire_shouldLeaveAlone_whoIsAtAnotherStep(int step) {
        play.startQuest(player, NAME, step);
        bag.with(CROSS, 1);

        sees(play.npc(VAMPIRE_DORIAN), player);

        assertThat(bag.content()).isEqualTo(Map.of(CROSS, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        verifyNoInteractions(speech);
    }

    @Test
    void vampire_shouldLeaveAlone_whoIsNotOnTheQuest() {
        sees(play.npc(VAMPIRE_DORIAN), player);

        assertThat(bag.content()).isEmpty();
        verifyNoInteractions(speech);
    }

    @Test
    void vampire_shouldLeaveAloneASummon_whoseOwnerHeDoesNotSee() {
        play.startQuest(player, NAME, 3);
        bag.with(CROSS, 1);
        final Summon summon = mock(Summon.class);
        when(summon.asPlayer()).thenReturn(player);

        sees(play.npc(VAMPIRE_DORIAN), summon);

        assertThat(bag.content()).isEqualTo(Map.of(CROSS, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
        verifyNoInteractions(speech);
    }

    @Test
    void dorian_shouldBelieve_whoHasLostTheBrokenCross() {
        play.startQuest(player, NAME, 4);

        play.click(player, DORIAN, "31389-19.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
        assertThat(play.pagesOf(player)).containsExactly("31389-19.html");
    }

    @Test
    void hairpin_shouldBeGivenAgain_onlyUntilTheMaidHasIt() {
        play.startQuest(player, NAME, 7);
        bag.with(LETTER, 1);
        play.talk(player, DORIAN);
        bag.takeAll(player, HAIRPIN);

        play.click(player, MAID, "31532-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));
        play.talk(player, DORIAN);
        play.talk(player, DORIAN);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L, HAIRPIN, 1L));
        play.click(player, MAID, "31532-07.html");
        play.talk(player, DORIAN);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void maid_shouldGoOnWhereThePlayerStopped_andNotBeforeTheHairpin() {
        play.startQuest(player, NAME, 8);
        play.click(player, MAID, "31532-10.html");
        play.click(player, MAID, "31532-14.html");
        play.click(player, MAID, "31532-19.html");
        assertThat(play.pagesOf(player)).isEmpty();
        bag.with(HAIRPIN, 1);

        play.talk(player, MAID);
        play.click(player, MAID, "31532-07.html");
        play.talk(player, MAID);
        play.click(player, MAID, "31532-10.html");
        play.talk(player, MAID);
        play.click(player, MAID, "31532-14.html");
        play.talk(player, MAID);
        play.click(player, MAID, "31532-19.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(9);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31532-07a.html",
                        "31532-06.html",
                        "31532-08.html",
                        "31532-10.html",
                        "31532-11.html",
                        "31532-14.html",
                        "31532-15.html",
                        "31532-19.html");
    }

    @ParameterizedTest
    @ValueSource(ints = {21557, 21558, 21560, 21563, 21564, 21565, 21566, 21567})
    void monster_shouldHaveADoll_withAChanceOfTenPercent(int monster) {
        play.startQuest(player, NAME, 9);

        play.kill(player, monster);

        assertThat(bag.chanceOf(DOLL)).isEqualTo(0.1);
        assertThat(bag.content()).isEqualTo(Map.of(DOLL, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
    }

    @Test
    void doll_shouldBeHuntedAgain_onlyUntilTheWizardHasSeenIt() {
        play.startQuest(player, NAME, 9);
        play.kill(player, BONE_SNATCHER);
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
        bag.takeAll(player, DOLL);

        play.click(player, WIZARD, "31522-03.html");
        play.click(player, WIZARD, "31522-08.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
        play.kill(player, BONE_SNATCHER);
        play.kill(player, BONE_SNATCHER);
        assertThat(bag.content()).isEqualTo(Map.of(DOLL, 1L));
        play.click(player, WIZARD, "31522-03.html");
        play.kill(player, BONE_SNATCHER);
        assertThat(bag.content()).isEmpty();
        play.talk(player, WIZARD);
        play.click(player, WIZARD, "31522-08.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(11);
        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "31522-03.html", "31522-04.html", "31522-08.html");
    }

    @Test
    void wizard_shouldRewardOnce() {
        play.startQuest(player, NAME, 11);

        play.click(player, WIZARD, "31522-21.html");
        play.click(player, WIZARD, "31522-21.html");

        assertThat(bag.content()).isEqualTo(Map.of(TOTEM, 1L));
        verify(quests).rewardExperience(player, 242_105, 22_529);
        assertThat(play.pagesOf(player)).containsExactly("31522-21.html");
    }

    private void sees(Npc npc, Creature seen) {
        WorldLoopExtension.runInPass(() -> npc.getTemplate()
                .getListeners(EventType.ON_CREATURE_SEE)
                .forEach(listener -> listener.executeEvent(new OnCreatureSee(npc, seen))));
        // Turns the test red when the script has failed.
        play.pass(Duration.ZERO);
    }
}
