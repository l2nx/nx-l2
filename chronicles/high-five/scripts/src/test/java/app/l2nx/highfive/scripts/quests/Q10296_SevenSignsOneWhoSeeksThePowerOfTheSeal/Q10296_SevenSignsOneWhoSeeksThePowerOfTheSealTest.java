/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Etis himself belongs to the script of the monastery, which tells the quest of his death. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10296_SevenSignsOneWhoSeeksThePowerOfTheSealTest {
    private static final String NAME = "Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal";
    private static final String TOMB_OF_SOLINA = "Q10295_SevenSignsSolinasTomb";
    private static final int HARDIN = 30832;
    private static final int FRANZ = 32597;
    private static final int ELCADIA_IN_THE_TENT = 32784;
    private static final int ELCADIA_IN_THE_MONASTERY = 32787;
    private static final int ERIS = 32792;
    private static final int ODD_GLOBE = 32815;
    private static final int CERTIFICATE_OF_DAWN = 17265;
    private static final String NOTHING_HERE = "noquest.htm";
    private static final String REWARD = "32597-03.html";
    private static final int LISTEN_TO_ERIS = 1;
    private static final int DEFEAT_THE_INTRUDER = 2;
    private static final int RETURN_TO_THE_TENT = 3;
    private static final int MEET_HARDIN = 4;
    private static final int REPORT_TO_FRANZ = 5;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal(quests, bag));
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        player = play.player();
        WorldLoopExtension.runInPass(() -> {
            PlayerClasses.setIndex(player, 0);
            ScriptManager.getInstance().addNewQuest(new Quest(10295, TOMB_OF_SOLINA));
        });
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void globe_shouldBringBackToEris_whoHasSeenTheTomb() {
        when(player.getLevel()).thenReturn(81);

        play.talk(player, ODD_GLOBE);
        play.talk(player, ERIS);
        play.finishQuest(player, TOMB_OF_SOLINA);
        play.talk(player, ODD_GLOBE);
        play.talk(player, ERIS);

        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE, NOTHING_HERE, "32815-01.html", "32792-01.htm");
    }

    @Test
    void deathOfEtis_shouldCount_onlyAfterTheWordOfEris() {
        play.startQuest(player, NAME, LISTEN_TO_ERIS);

        defeatEtis();
        play.talk(player, ERIS);
        assertThat(isExpectedInTheTent()).isFalse();
        play.talk(player, ELCADIA_IN_THE_MONASTERY);
        play.talk(player, ELCADIA_IN_THE_TENT);
        defeatEtis();
        play.talk(player, ELCADIA_IN_THE_MONASTERY);

        assertThat(play.pagesOf(player))
                .containsExactly("32792-05.html", "32787-03.html", NOTHING_HERE, "32787-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_THE_TENT);
        assertThat(isExpectedInTheTent()).isTrue();
    }

    /** The page of Eris leads into the room of Etis, and the instance would call another one there. */
    @Test
    void eris_shouldLeadToEtis_onlyWhileHeLives() {
        play.startQuest(player, NAME, DEFEAT_THE_INTRUDER);

        play.talk(player, ERIS);
        play.talk(player, ODD_GLOBE);
        defeatEtis();
        play.talk(player, ERIS);
        play.talk(player, ODD_GLOBE);

        assertThat(play.pagesOf(player))
                .containsExactly("32792-06.html", "32815-01.html", NOTHING_HERE, "32815-02.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(DEFEAT_THE_INTRUDER);
    }

    @Test
    void elcadia_shouldReceiveInHerTent_whoLeftTheMonasteryWithoutAWord() {
        play.startQuest(player, NAME, DEFEAT_THE_INTRUDER);
        defeatEtis();

        assertThat(isExpectedInTheTent()).isTrue();
        play.talk(player, ELCADIA_IN_THE_TENT);
        play.click(player, ELCADIA_IN_THE_TENT, "32784-02.html");
        play.click(player, ELCADIA_IN_THE_TENT, "32784-03.html");

        assertThat(play.pagesOf(player)).containsExactly("32784-01.html", "32784-02.html", "32784-03.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_HARDIN);
        assertThat(isExpectedInTheTent()).isFalse();
    }

    @Test
    void elcadiaInTheMonastery_shouldNotSendBack_whoIsFurther() {
        play.startQuest(player, NAME, MEET_HARDIN);

        play.talk(player, ELCADIA_IN_THE_MONASTERY);

        assertThat(play.pagesOf(player)).containsExactly("32787-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_HARDIN);
    }

    @Test
    void franz_shouldPayOnce_afterHardin() {
        play.startQuest(player, NAME, MEET_HARDIN);

        play.click(player, FRANZ, REWARD);
        play.click(player, HARDIN, "30832-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_TO_FRANZ);
        play.click(player, FRANZ, REWARD);
        play.click(player, FRANZ, REWARD);

        assertThat(play.pagesOf(player)).containsExactly("30832-04.html", "32597-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(CERTIFICATE_OF_DAWN, 1L));
        verify(quests).rewardExperience(player, 125_000_000, 12_500_000);
    }

    @Test
    void franz_shouldNotPayASubclass() {
        play.startQuest(player, NAME, REPORT_TO_FRANZ);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));

        play.click(player, FRANZ, REWARD);

        assertThat(play.pagesOf(player)).containsExactly(REWARD);
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_TO_FRANZ);
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
    }

    private void defeatEtis() {
        WorldLoopExtension.runInPass(() -> Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.defeatEtis(quests, player));
    }

    private boolean isExpectedInTheTent() {
        return WorldLoopExtension.<Boolean>callInPass(
                () -> Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.isExpectedInTheTent(quests, player));
    }
}
