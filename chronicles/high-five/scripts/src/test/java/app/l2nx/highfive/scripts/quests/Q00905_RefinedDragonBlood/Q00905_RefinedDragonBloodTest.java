/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00905_RefinedDragonBlood;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00905_RefinedDragonBloodTest {
    private static final String NAME = "Q00905_RefinedDragonBlood";
    private static final int SOUL = 32864;
    private static final int OTHER_SOUL = 32891;
    private static final int RED = 21913;
    private static final int BLUE = 21914;
    private static final int REFINED_RED = 21903;
    private static final int REFINED_BLUE = 21904;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00905_RefinedDragonBlood(new Quests(), bag));

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "the monster {0} gives the item {1}")
    @CsvSource({
        "22844, 21914",
        "22845, 21914",
        "22846, 21914",
        "22847, 21914",
        "22848, 21913",
        "22849, 21913",
        "22850, 21913",
        "22851, 21913",
        "22852, 21914",
        "22853, 21914"
    })
    void monster_shouldGiveItsBlood(int monster, int blood) {
        final Player player = play.player();
        play.startQuest(player, NAME, 1);

        play.kill(player, monster);

        assertThat(bag.content()).containsOnlyKeys(blood);
        assertThat(bag.count(player, blood)).isEqualTo(1);
        assertThat(bag.chanceOf(blood)).isEqualTo(1);
    }

    @ParameterizedTest(name = "with {0} red and {1} blue the last {2} leads to step {3}")
    @CsvSource({"9, 10, 22848, 2", "10, 9, 22844, 2", "9, 9, 22848, 1", "8, 10, 22848, 1", "10, 8, 22844, 1"})
    void hunt_shouldEnd_withTenOfEach(int red, int blue, int monster, int step) {
        final Player player = play.player();
        play.startQuest(player, NAME, 1);
        bag.with(RED, red).with(BLUE, blue);

        play.kill(player, monster);

        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }

    @Test
    void kill_shouldCount_forEveryMemberOfTheParty_whoHasTheQuest() {
        final Player killer = play.player();
        final Player member = play.player();
        final Player stranger = play.player();
        play.startQuest(member, NAME, 1);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member, stranger)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        when(killer.isInParty()).thenReturn(true);
        bag.with(RED, 3);

        play.kill(killer, 22848);

        // The one bag of the test: one drop for the one member who has the quest.
        assertThat(bag.count(member, RED)).isEqualTo(4);
    }

    @ParameterizedTest(name = "the link {0} gives the item {1} and no other")
    @CsvSource({"32864-11.html, 21903, 21904", "32864-12.html, 21904, 21903"})
    void soul_shouldGiveTheChosenBlood_once(String link, int given, int other) {
        final Player player = player(83);
        play.startQuest(player, NAME, 2);

        play.talk(player, SOUL);
        play.talk(player, SOUL);
        play.click(player, SOUL, link);
        play.click(player, SOUL, link);
        play.talk(player, OTHER_SOUL);

        assertThat(bag.count(player, given)).isEqualTo(1);
        assertThat(bag.count(player, other)).isZero();
        assertThat(play.pagesOf(player)).containsExactly("32864-07.html", "32864-08.html", link, "32864-03.html");
    }

    @Test
    void reward_shouldBeRefused_belowTheLevel() {
        final Player player = player(82);
        play.startQuest(player, NAME, 2);

        play.click(player, SOUL, "32864-11.html");
        play.click(player, SOUL, "32864-12.html");

        assertThat(bag.count(player, REFINED_RED)).isZero();
        assertThat(bag.count(player, REFINED_BLUE)).isZero();
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "noquest.htm");
    }

    @Test
    void soul_shouldOfferTheQuest_fromTheLevelOn() {
        final Player low = player(82);
        final Player high = player(83);

        play.talk(low, SOUL);
        play.talk(high, SOUL);
        play.click(high, SOUL, "32864-04.htm");
        play.click(high, SOUL, "32864-05.htm");

        assertThat(play.pagesOf(low)).containsExactly("32864-02.html");
        assertThat(play.pagesOf(high)).containsExactly("32864-01.htm", "32864-04.htm", "32864-05.htm");
        assertThat(play.stepOf(high, NAME)).isEqualTo(1);
    }

    private Player player(int level) {
        final Player player = play.player();
        when(player.getLevel()).thenReturn(level);
        return player;
    }
}
