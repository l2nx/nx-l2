/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00196_SevenSignsSealOfTheEmperor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00196_SevenSignsSealOfTheEmperorTest {
    private static final String NAME = "Q00196_SevenSignsSealOfTheEmperor";
    private static final int IASON_HEINE = 30969;
    private static final int MERCHANT_OF_MAMMON = 32584;
    private static final int SHUNAIMAN = 32586;
    private static final int WOOD = 32593;
    private static final int COURT_MAGICIAN = 32598;
    private static final int ELMOREDEN_HOLY_WATER = 13808;
    private static final int COURT_MAGICIANS_MAGIC_STAFF = 13809;
    private static final int SEAL_OF_BINDING = 13846;
    private static final int SACRED_SWORD_OF_EINHASAD = 15310;
    private static final int CALL_THE_MERCHANT = 1;
    private static final int RETURN_TO_HEINE = 2;
    private static final int FIND_THE_PROMISE = 3;
    private static final int ACTIVATE_THE_DEVICES = 4;
    private static final int REPORT_THE_CLUES = 5;
    private static final int MEET_WOOD = 6;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Npc> merchants = new ArrayList<>();
    private MockedStatic<World> world;
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00196_SevenSignsSealOfTheEmperor(quests, bag, spawns, speech, ScriptPlay.timers()));
        when(spawns.spawn(MERCHANT_OF_MAMMON, new Location(109743, 219975, -3512)))
                .thenAnswer(_ -> {
                    final Npc merchant = play.npc(MERCHANT_OF_MAMMON);
                    merchants.add(merchant);
                    return merchant;
                });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    when(npc.isDecayed()).thenReturn(true);
                    Lives.end(npc);
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void merchant_shouldTalkOnlyWithWhoCalledHim_alsoWhenAnotherIsFaster() {
        final Player player = player(11, CALL_THE_MERCHANT);
        final Player stranger = player(12, CALL_THE_MERCHANT);
        play.click(player, IASON_HEINE, "ssq_mammon");

        play.click(stranger, IASON_HEINE, "ssq_mammon");
        play.talk(stranger, merchants.getFirst());
        play.click(stranger, merchants.getFirst(), "32584-02.html");
        play.click(stranger, merchants.getFirst(), "32584-05.html");
        play.talk(player, merchants.getFirst());
        play.click(player, merchants.getFirst(), "32584-05.html");

        assertThat(merchants).hasSize(1);
        assertThat(play.pagesOf(stranger))
                .containsExactly("30969-07.html", "32584-06.html", "32584-06.html", "32584-06.html");
        assertThat(play.stepOf(stranger, NAME)).isEqualTo(CALL_THE_MERCHANT);
        assertThat(play.pagesOf(player)).containsExactly("30969-06.html", "32584-01.html", "32584-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_HEINE);
    }

    @Test
    void nextPlayer_shouldCallTheMerchant_asSoonAsHeHasGone() {
        final Player player = player(11, CALL_THE_MERCHANT);
        play.click(player, IASON_HEINE, "ssq_mammon");
        play.click(player, merchants.getFirst(), "32584-05.html");
        final Player next = player(12, CALL_THE_MERCHANT);

        play.click(next, IASON_HEINE, "ssq_mammon");
        play.talk(next, merchants.getLast());

        assertThat(merchants).hasSize(2);
        assertThat(play.pagesOf(next)).containsExactly("30969-06.html", "32584-01.html");
    }

    @Test
    void merchant_shouldLeave_afterTwoMinutes() {
        play.click(player(11, CALL_THE_MERCHANT), IASON_HEINE, "ssq_mammon");

        play.pass(Duration.ofSeconds(119));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(merchants.getFirst());
        verify(speech).say(merchants.getFirst(), NpcStringId.THE_ANCIENT_PROMISE_TO_THE_EMPEROR_HAS_BEEN_FULFILLED);
    }

    @Test
    void merchant_shouldLeave_withWhoCalledHim() {
        play.click(player(11, CALL_THE_MERCHANT), IASON_HEINE, "ssq_mammon");
        world.when(() -> World.getPlayer(11)).thenReturn(null);

        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(merchants.getFirst());
    }

    @Test
    void merchant_shouldLeave_whenWhoCalledHimHasComeBackAsAnotherObject() {
        play.click(player(11, CALL_THE_MERCHANT), IASON_HEINE, "ssq_mammon");
        play.pass(Duration.ofSeconds(1));
        verify(spawns, never()).despawn(any());

        player(11, CALL_THE_MERCHANT);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(merchants.getFirst());
    }

    @Test
    void magician_shouldHaveOneStaff() {
        final Player player = player(11, FIND_THE_PROMISE);

        play.click(player, COURT_MAGICIAN, "32598-02.html");
        play.click(player, COURT_MAGICIAN, "32598-02.html");

        assertThat(bag.content()).isEqualTo(Map.of(COURT_MAGICIANS_MAGIC_STAFF, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32598-02.html", "32598-03.html");
    }

    @Test
    void shunaiman_shouldGiveTheWaterAndTheSwordAgain_whenBothAreLost_andOnlyOnce() {
        final Player player = player(11, ACTIVATE_THE_DEVICES);

        play.talk(player, SHUNAIMAN);
        play.talk(player, SHUNAIMAN);

        assertThat(play.pagesOf(player)).containsExactly("32586-09.html", "32586-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(ELMOREDEN_HOLY_WATER, 1L, SACRED_SWORD_OF_EINHASAD, 1L));
    }

    @ParameterizedTest
    @ValueSource(ints = {ELMOREDEN_HOLY_WATER, SACRED_SWORD_OF_EINHASAD})
    void shunaiman_shouldGiveOnlyWhatIsMissing(int held) {
        bag.with(held, 1);

        play.talk(player(11, ACTIVATE_THE_DEVICES), SHUNAIMAN);

        assertThat(bag.content()).isEqualTo(Map.of(ELMOREDEN_HOLY_WATER, 1L, SACRED_SWORD_OF_EINHASAD, 1L));
    }

    @Test
    void shunaiman_shouldWantAllFourSeals_andTakeEverything() {
        final Player player = player(11, ACTIVATE_THE_DEVICES);
        bag.with(ELMOREDEN_HOLY_WATER, 1)
                .with(SACRED_SWORD_OF_EINHASAD, 1)
                .with(COURT_MAGICIANS_MAGIC_STAFF, 1)
                .with(SEAL_OF_BINDING, 3);

        play.click(player, SHUNAIMAN, "32586-14.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(ACTIVATE_THE_DEVICES);
        assertThat(bag.content()).hasSize(4);
        bag.with(SEAL_OF_BINDING, 1);
        play.click(player, SHUNAIMAN, "32586-14.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(REPORT_THE_CLUES);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void wood_shouldPayOnce_andOnlyAtTheLevelOfTheQuest() {
        final Player player = player(11, MEET_WOOD);

        when(player.getLevel()).thenReturn(78);
        play.click(player, WOOD, "finish");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_WOOD);
        when(player.getLevel()).thenReturn(79);
        play.click(player, WOOD, "finish");
        play.click(player, WOOD, "finish");

        verify(quests).rewardExperience(player, 52_518_015, 5_817_677);
        assertThat(play.pagesOf(player)).containsExactly("level_check.html", "32593-02.html");
    }

    private Player player(int id, int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(id);
        when(player.getLevel()).thenReturn(79);
        world.when(() -> World.getPlayer(id)).thenReturn(player);
        play.startQuest(player, NAME, step);
        return player;
    }
}
