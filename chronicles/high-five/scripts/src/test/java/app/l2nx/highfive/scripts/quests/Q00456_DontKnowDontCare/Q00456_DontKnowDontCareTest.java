/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00456_DontKnowDontCare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00456_DontKnowDontCareTest {
    // Of its own for each test: a corpse leaves its timer behind.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final String NAME = "Q00456_DontKnowDontCare";
    private static final int SOUL = 32864;
    private static final int DRAKE_LORD = 25725;
    private static final int DRAKE_LORD_CORPSE = 32884;
    private static final int DRAKE_LORD_ESSENCE = 17251;
    private static final int BEHEMOTH_LEADER_ESSENCE = 17252;
    private static final int DRAGON_BEAST_ESSENCE = 17253;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final CommandChannel channel = mock(CommandChannel.class);
    private final Party party = mock(Party.class);
    private MockedStatic<LocationUtil> distances;
    private ScriptPlay play;
    private Attackable corpse;

    @BeforeEach
    void begin() {
        distances = mockStatic(LocationUtil.class);
        distances
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        play = new ScriptPlay(new Q00456_DontKnowDontCare(
                new Quests(), bag, new Parties(), spawns, mock(Speech.class), ScriptPlay.timers()));
        corpse = play.npc(DRAKE_LORD_CORPSE);
        WorldLoopExtension.runInPass(() -> Lives.begin(corpse));
        when(spawns.spawnNear(anyInt(), any())).thenReturn(corpse);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
    }

    @AfterEach
    void close() {
        play.close();
        distances.close();
    }

    @Test
    void corpse_shouldGiveTheEssenceOncePerRaid_whateverBecameOfIt() {
        final Player raider = raider(1);
        play.startQuest(raider, NAME, 1);
        killTheBoss(18, raider);

        play.firstTalk(raider, corpse);
        play.firstTalk(raider, corpse);
        assertThat(bag.count(raider, DRAKE_LORD_ESSENCE)).isEqualTo(1);
        bag.takeAll(raider, DRAKE_LORD_ESSENCE);
        play.firstTalk(raider, corpse);

        assertThat(bag.count(raider, DRAKE_LORD_ESSENCE)).isZero();
        assertThat(play.pagesOf(raider)).containsExactly("32884-01.html", "32884-03.html", "32884-02.html");
    }

    @ParameterizedTest(name = "a channel of {0} leaves a corpse: {1}")
    @CsvSource({"17, false", "18, true"})
    void boss_shouldLeaveACorpse_onlyForAChannelOfEighteen(int members, boolean left) {
        final Player raider = raider(1);
        play.startQuest(raider, NAME, 1);

        killTheBoss(members, raider);
        play.firstTalk(raider, corpse);

        assertThat(bag.count(raider, DRAKE_LORD_ESSENCE)).isEqualTo(left ? 1 : 0);
    }

    @Test
    void essence_shouldBeOnlyForWhoFoughtNear() {
        final Player killer = raider(1);
        final Player absent = raider(2);
        play.startQuest(absent, NAME, 1);
        killTheBoss(18, killer, absent);

        play.firstTalk(absent, corpse);

        assertThat(bag.count(absent, DRAKE_LORD_ESSENCE)).isZero();
        assertThat(play.pagesOf(absent)).containsExactly("32884-02.html");
    }

    @Test
    void boss_shouldLeaveNoCorpse_whenEverybodyWhoFoughtIsFarFromIt() {
        distances
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(Attackable.class), any(), anyBoolean()))
                .thenReturn(false);

        killTheBoss(18, raider(1));

        verify(spawns, never()).spawnNear(anyInt(), any());
    }

    @Test
    void corpse_shouldLeave_afterFiveMinutes() {
        killTheBoss(18, raider(1));

        play.pass(Duration.ofSeconds(299));
        verify(spawns, never()).despawn(corpse);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(corpse);
    }

    @ParameterizedTest(name = "without the essence {0} the hunt goes on")
    @ValueSource(ints = {DRAKE_LORD_ESSENCE, BEHEMOTH_LEADER_ESSENCE, DRAGON_BEAST_ESSENCE})
    void soul_shouldPayOnce_onlyForAllThreeEssences(int missing) {
        final Player player = raider(1);
        play.startQuest(player, NAME, 2);
        for (int essence : List.of(DRAKE_LORD_ESSENCE, BEHEMOTH_LEADER_ESSENCE, DRAGON_BEAST_ESSENCE)) {
            if (essence != missing) {
                bag.with(essence, 1);
            }
        }

        play.talk(player, SOUL);
        assertThat(bag.content()).hasSize(2);
        bag.with(missing, 1);
        play.talk(player, SOUL);
        play.talk(player, SOUL);

        // The essences leave the real inventory with the quest; the fourth item is the reward.
        assertThat(bag.content()).hasSize(4);
        assertThat(play.pagesOf(player)).containsExactly("32864-09.html", "32864-10.html", "32864-02.html");
    }

    @Test
    void lastEssence_shouldEndTheHunt_andALostOneIsTakenAgain() {
        final Player raider = raider(1);
        play.startQuest(raider, NAME, 1);
        bag.with(BEHEMOTH_LEADER_ESSENCE, 1).with(DRAGON_BEAST_ESSENCE, 1);
        killTheBoss(18, raider);
        play.firstTalk(raider, corpse);
        assertThat(play.stepOf(raider, NAME)).isEqualTo(2);

        bag.takeAll(raider, DRAKE_LORD_ESSENCE);
        killTheBoss(18, raider);
        play.firstTalk(raider, corpse);

        assertThat(bag.count(raider, DRAKE_LORD_ESSENCE)).isEqualTo(1);
    }

    @Test
    void soul_shouldOffer_fromTheLevelOn() {
        final Player low = raider(1);
        final Player high = raider(2);
        when(low.getLevel()).thenReturn(79);
        when(high.getLevel()).thenReturn(80);

        play.talk(low, SOUL);
        play.talk(high, SOUL);
        for (String page : List.of("32864-04.htm", "32864-05.htm", "32864-06.htm", "32864-07.htm")) {
            play.click(high, SOUL, page);
        }
        play.talk(high, SOUL);

        assertThat(play.pagesOf(low)).containsExactly("32864-03.html");
        assertThat(play.pagesOf(high))
                .containsExactly(
                        "32864-01.htm",
                        "32864-04.htm",
                        "32864-05.htm",
                        "32864-06.htm",
                        "32864-07.htm",
                        "32864-08.html");
    }

    private Player raider(int handle) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.isInParty()).thenReturn(true);
        when(player.getParty()).thenReturn(party);
        return player;
    }

    /** @param others of the channel; those who have not struck the boss make it as large as it has to be */
    private void killTheBoss(int members, Player fighter, Player... others) {
        final List<Player> raid = new ArrayList<>(List.of(others));
        raid.add(fighter);
        while (raid.size() < members) {
            raid.add(raider(100 + raid.size()));
        }
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(raid))
                .when(channel)
                .collectMembers(any());
        final Attackable boss = play.npc(DRAKE_LORD);
        when(boss.isInAggroList(fighter)).thenReturn(true);
        play.kill(fighter, boss);
    }
}
