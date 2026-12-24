/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10294_SevenSignsToTheMonasteryOfSilence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10294_SevenSignsToTheMonasteryOfSilenceTest {
    private static final String NAME = "Q10294_SevenSignsToTheMonasteryOfSilence";
    private static final int MONASTERY = 7;
    private static final int ELCADIA = 32787;
    private static final int ERIS = 32792;
    private static final int SOLINA = 32793;
    private static final int JUDE = 32797;
    private static final int RELIC_GUARDIAN = 32803;
    private static final int[] WATCHERS = {32804, 32805, 32806, 32807};
    private static final int[] DESKS = {32821, 32825, 32829, 32833};
    private static final int ODD_GLOBE = 32815;
    private static final int VAMPIRIC_RAGE = 6727;
    private static final int RESIST_HOLY = 6729;
    private static final int FIND_THE_BOOKS = 2;
    private static final int RETURN_TO_ERIS = 3;

    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Casting casting = mock(Casting.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(
                new Q10294_SevenSignsToTheMonasteryOfSilence(quests, spawns, ScriptPlay.timers(), casting, scenes));
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any(), eq(MONASTERY))).thenAnswer(call -> play.npc(call.getArgument(0)));
        player = play.player();
        when(scenes.forPlayer(player)).thenReturn(scene);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "without the book {0}")
    @ValueSource(ints = {1, 2, 3, 4})
    void relicGuardian_shouldWantAllFourBooks(int missing) {
        play.startQuest(player, NAME, FIND_THE_BOOKS);
        for (int number = 1; number <= 4; number++) {
            if (number != missing) {
                read(number);
            }
        }

        play.talk(player, RELIC_GUARDIAN);
        verify(scene, never()).movie(any());
        assertThat(play.stepOf(player, NAME)).isEqualTo(FIND_THE_BOOKS);
        read(missing);
        verify(scene).movie(Movie.SSQ2_HOLY_BURIAL_GROUND_CLOSING);
        play.talk(player, RELIC_GUARDIAN);

        assertThat(play.pagesOf(player)).endsWith("32803-01.html", "32821-02.html", "32803-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_ERIS);
    }

    @ParameterizedTest(name = "the book {0}")
    @ValueSource(ints = {1, 2, 3, 4})
    void watcher_shouldAskForTheBookOfHisRoom(int number) {
        final int watcher = WATCHERS[number - 1];
        play.startQuest(player, NAME, FIND_THE_BOOKS);
        for (int other = 1; other <= 4; other++) {
            if (other != number) {
                read(other);
            }
        }

        play.click(player, watcher, "DONE" + number);
        read(number);
        play.click(player, watcher, "DONE" + number);

        assertThat(play.pagesOf(player)).endsWith(watcher + "-03.html", "32821-02.html", watcher + "-05.html");
    }

    @Test
    void bookThatWasRead_shouldCallNobodyAgain() {
        play.startQuest(player, NAME, FIND_THE_BOOKS);
        final Npc desk = desk(1);

        play.click(player, desk, "RIGHT_BOOK1");
        play.click(player, desk, "RIGHT_BOOK1");
        play.talk(player, desk);
        play.pass(Duration.ofSeconds(21));
        verify(spawns, never()).spawn(anyInt(), any(), anyInt());
        play.pass(Duration.ofSeconds(1));

        final Location place = new Location(88655, -250591, -8320, 144);
        verify(spawns).spawn(32888, place, MONASTERY);
        verify(spawns).spawn(27415, place, MONASTERY);
        verify(spawns, times(2)).spawn(22125, place, MONASTERY);
        verify(scenes).changeLook(desk, 1);
        assertThat(play.pagesOf(player)).containsExactly("32821-02.html", "32821-03.html");
    }

    @ParameterizedTest(name = "the book {0} calls {1}")
    @CsvSource({"3, " + JUDE, "4, " + SOLINA})
    void bookOfAPhantom_shouldCallItOnce_withItsBlessing(int number, int phantom) {
        play.startQuest(player, NAME, FIND_THE_BOOKS);

        read(number);
        read(number);

        verify(spawns).spawn(eq(phantom), any(), eq(MONASTERY));
        verify(casting)
                .cast(
                        argThat(npc -> npc.getId() == phantom),
                        eq(player),
                        argThat(skill -> skill.getSkillId() == RESIST_HOLY));
    }

    @Test
    void secondBook_shouldBlessTheReader() {
        play.startQuest(player, NAME, FIND_THE_BOOKS);

        read(2);

        verify(casting)
                .cast(
                        argThat(npc -> npc.getId() == DESKS[1]),
                        eq(player),
                        argThat(skill -> skill.getSkillId() == VAMPIRIC_RAGE));
    }

    @ParameterizedTest(name = "a mage: {0}")
    @CsvSource({"true, 6714 6721 6722 6717", "false, 6714 6715 6716 6717"})
    void elcadia_shouldGiveAllFourBlessings(boolean mage, String blessings) {
        when(player.isMageClass()).thenReturn(mage);

        play.click(player, ELCADIA, "BUFF");

        for (String blessing : blessings.split(" ")) {
            verify(casting)
                    .strikeEach(
                            eq(List.of(player)), argThat(skill -> skill.getSkillId() == Integer.parseInt(blessing)));
        }
    }

    @Test
    void globe_shouldLeadBackToEris_atTheLastStepToo() {
        play.talk(player, ODD_GLOBE);
        play.startQuest(player, NAME, RETURN_TO_ERIS);
        play.talk(player, ODD_GLOBE);
        play.finishQuest(player, NAME);
        play.talk(player, ODD_GLOBE);

        assertThat(play.pagesOf(player)).containsExactly("32815-01.html", "32815-01.html", "32815-01.html");
    }

    @Test
    void eris_shouldRewardOnce_andNoSubclass() {
        play.startQuest(player, NAME, RETURN_TO_ERIS);

        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
        play.talk(player, ERIS);
        play.click(player, ERIS, "32792-08.html");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        play.talk(player, ERIS);
        play.click(player, ERIS, "32792-08.html");
        play.click(player, ERIS, "32792-08.html");

        assertThat(play.pagesOf(player))
                .containsExactly("32792-09.html", "32792-09.html", "32792-07.html", "32792-08.html");
        verify(quests).rewardExperience(player, 25_000_000, 2_500_000);
    }

    private void read(int number) {
        play.click(player, desk(number), "RIGHT_BOOK" + number);
    }

    private Npc desk(int number) {
        final Npc desk = play.npc(DESKS[number - 1]);
        when(desk.getInstanceId()).thenReturn(MONASTERY);
        return desk;
    }
}
