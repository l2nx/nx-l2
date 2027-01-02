/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10295_SevenSignsSolinasTomb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The guardians themselves belong to the script of the monastery, which tells the quest of their death. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10295_SevenSignsSolinasTombTest {
    private static final String NAME = "Q10295_SevenSignsSolinasTomb";
    private static final int ELCADIA = 32787;
    private static final int ERIS = 32792;
    private static final int SOLINA = 32793;
    private static final int DEVICE_TO_THE_CASKET_ROOM = 32837;
    private static final int TOMB = 32843;
    private static final int DEVICE_TO_THE_OFFICE = 32844;
    private static final int SCROLL = 17228;
    private static final String NOTHING_HERE = "noquest.htm";
    private static final int DEFEAT_THE_GUARDIANS = 1;
    private static final int LISTEN_TO_SOLINA = 2;
    private static final int RETURN_TO_ERIS = 3;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q10295_SevenSignsSolinasTomb(quests, bag));
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        player = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"17228, 32859, 32838", "17229, 32860, 32839", "17230, 32858, 32840", "17231, 32857, 32841"})
    void altar_shouldGiveItsRelic_againWhenItIsGone(int relic, int altar, int device) {
        play.startQuest(player, NAME, DEFEAT_THE_GUARDIANS);

        play.click(player, device, device + "-02.html");
        play.click(player, altar, altar + "-02.html");
        play.click(player, altar, altar + "-02.html");
        play.click(player, device, device + "-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(relic, 1L));
        bag.takeAll(player, relic);
        play.click(player, altar, altar + "-02.html");

        assertThat(bag.content()).isEqualTo(Map.of(relic, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        device + "-03.html",
                        altar + "-03.html",
                        altar + "-02.html",
                        device + "-02.html",
                        altar + "-03.html");
    }

    @Test
    void brokenSeal_shouldOpenTheWay_andEndTheRelics() {
        play.startQuest(player, NAME, DEFEAT_THE_GUARDIANS);
        bag.with(SCROLL, 1);

        play.talk(player, DEVICE_TO_THE_CASKET_ROOM);
        play.talk(player, TOMB);
        play.talk(player, ERIS);
        assertThat(bag.content()).isEqualTo(Map.of(SCROLL, 1L));
        tell(Q10295_SevenSignsSolinasTomb::breakTheSeal);
        play.talk(player, DEVICE_TO_THE_CASKET_ROOM);
        play.click(player, 32859, "32859-02.html");
        play.talk(player, TOMB);
        play.talk(player, ERIS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32837-03.html",
                        NOTHING_HERE,
                        "32792-12.html",
                        "32837-01.html",
                        "32843-01.html",
                        "32792-08.html");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void solina_shouldWait_untilBothRowsOfGuardiansAreDead() {
        play.startQuest(player, NAME, DEFEAT_THE_GUARDIANS);

        tell(Q10295_SevenSignsSolinasTomb::openTheTomb);
        play.talk(player, SOLINA);
        tell(Q10295_SevenSignsSolinasTomb::breakTheSeal);
        play.talk(player, SOLINA);
        play.click(player, SOLINA, "32793-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(DEFEAT_THE_GUARDIANS);
        tell(Q10295_SevenSignsSolinasTomb::openTheTomb);
        play.talk(player, SOLINA);
        play.talk(player, TOMB);
        play.talk(player, DEVICE_TO_THE_OFFICE);
        play.click(player, SOLINA, "32793-04.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        NOTHING_HERE, NOTHING_HERE, "32793-01.html", "32843-02.html", "32844-01.html", "32793-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(LISTEN_TO_SOLINA);
    }

    @Test
    void story_shouldGoOn_whereTheWindowWasClosed() {
        play.startQuest(player, NAME, LISTEN_TO_SOLINA);

        play.click(player, SOLINA, "32793-08.html");
        play.talk(player, SOLINA);
        play.talk(player, ELCADIA);
        play.click(player, SOLINA, "32793-05.html");
        play.talk(player, ELCADIA);
        play.talk(player, SOLINA);
        assertThat(play.stepOf(player, NAME)).isEqualTo(LISTEN_TO_SOLINA);
        play.click(player, SOLINA, "32793-08.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32793-09.html",
                        "32787-05.html",
                        "32793-05.html",
                        "32787-06.html",
                        "32793-10.html",
                        "32793-08.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_ERIS);
    }

    @Test
    void eris_shouldRewardOnce_andNoSubclass() {
        play.startQuest(player, NAME, RETURN_TO_ERIS);

        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
        play.talk(player, ERIS);
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        play.talk(player, ERIS);
        play.talk(player, ERIS);

        assertThat(play.pagesOf(player)).containsExactly("32792-10.html", "32792-11.html", "32792-07.html");
        verify(quests).rewardExperience(player, 125_000_000, 12_500_000);
    }

    private void tell(BiConsumer<Quests, Player> news) {
        WorldLoopExtension.runInPass(() -> news.accept(quests, player));
    }
}
