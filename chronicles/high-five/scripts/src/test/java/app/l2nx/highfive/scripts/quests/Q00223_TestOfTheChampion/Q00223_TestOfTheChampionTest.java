/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00223_TestOfTheChampion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class Q00223_TestOfTheChampionTest {
    private static final String NAME = "Q00223_TestOfTheChampion";
    private static final int GROOT = 30093;
    private static final int MOUEN = 30196;
    private static final int ASCALON = 30624;
    private static final int MASON = 30625;
    private static final int GROOTS_LETTER = 3282;
    private static final int MOUENS_2ND_ORDER = 3285;
    private static final int MOUENS_LETTER = 3286;
    private static final int EGG = 3287;
    private static final int VENOM = 3288;
    private static final int BILE = 3289;
    private static final int SCAVENGERS_HEAD = 3291;
    private static final int MARK = 3276;
    private static final int HARPY = 20145;
    /** So many that a call that comes for every second of them cannot fail to come. */
    private static final int MANY = 200;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final List<Npc> called = new ArrayList<>();
    private final ScriptPlay play =
            new ScriptPlay(new Q00223_TestOfTheChampion(quests, bag, ScriptPlay.timers(), spawns, ai));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Npc helper = play.npc(call.getArgument(0));
            called.add(helper);
            return helper;
        });
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of the level {1}: {2}")
    @CsvSource({
        "WARRIOR, 39, 30624-03.htm",
        "ORC_RAIDER, 39, 30624-04.html",
        "WARRIOR, 38, 30624-01.html",
        "ORC_RAIDER, 38, 30624-01.html",
        "ORC_MONK, 39, 30624-02.html"
    })
    void ascalon_shouldOfferTheTest_toHisClassesFromLevel39(PlayerClass playerClass, int level, String page) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ASCALON);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "step {0}: {2}")
    @CsvSource({
        "1, 30625, 30625-03.html, 3277, 3279, 2",
        "4, 30624, 30624-10.html, 3278, 3280, 5",
        "5, 30093, 30093-02.html, 3280, 3281, 6",
        "8, 30624, 30624-14.html, 3282, 3283, 9",
        "9, 30196, 30196-03.html, 3283, 3284, 10"
    })
    void letter_shouldBeHandedOverOnce(int step, int npc, String page, int brought, int received, int nextStep) {
        play.startQuest(player, NAME, step);

        play.click(player, npc, page);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(step);
        bag.with(brought, 1);
        play.click(player, npc, page);
        play.click(player, npc, page);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", page);
        assertThat(bag.content()).isEqualTo(Map.of(received, 1L));
        assertThat(step()).isEqualTo(nextStep);
    }

    @ParameterizedTest(name = "{0} at the step {1} leaves {3} of {2}")
    @CsvSource({
        "20780, 2, 3290, 1",
        "20145, 6, 3287, 2",
        "27088, 6, 3287, 2",
        "20158, 6, 3288, 3",
        "20553, 6, 3289, 3",
        "20551, 10, 3291, 1",
        "27089, 10, 3291, 1",
        "20577, 12, 3292, 1",
        "20578, 12, 3292, 1",
        "20579, 12, 3292, 1",
        "20580, 12, 3292, 1",
        "20581, 12, 3292, 1",
        "20582, 12, 3292, 1"
    })
    void monster_shouldLeaveItsTrophies(int monster, int step, int trophy, long count) {
        play.startQuest(player, NAME, step);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, count));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "{0} at the step {1}")
    @CsvSource({
        "20780, 2, 3290, 30625, 30625-04.html, 30625-05.html, 3278",
        "20582, 12, 3292, 30196, 30196-07.html, 30196-08.html, 3286"
    })
    void tenthTrophy_shouldEndTheHunt_andBeHandedOverOnce(
            int monster, int hunt, int trophy, int npc, String tooFew, String enough, int letter) {
        play.startQuest(player, NAME, hunt);
        bag.with(trophy, 8);

        play.kill(player, monster);
        play.talk(player, npc);
        assertThat(step()).isEqualTo(hunt);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(step()).isEqualTo(hunt + 1);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, 10L));
        play.talk(player, npc);
        play.talk(player, npc);

        assertThat(play.pagesOf(player)).hasSize(3).startsWith(tooFew, enough);
        assertThat(bag.content()).isEqualTo(Map.of(letter, 1L));
        assertThat(step()).isEqualTo(hunt + 2);
    }

    @Test
    void tenHeadsOfTheScavengers_shouldBeHandedOverOnce() {
        play.startQuest(player, NAME, 10);
        bag.with(SCAVENGERS_HEAD, 8);

        play.kill(player, 27089);
        play.talk(player, MOUEN);
        play.click(player, MOUEN, "30196-06.html");
        assertThat(step()).isEqualTo(10);
        play.kill(player, 20551);
        assertThat(step()).isEqualTo(11);
        play.talk(player, MOUEN);
        play.click(player, MOUEN, "30196-06.html");
        play.click(player, MOUEN, "30196-06.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30196-04.html", "noquest.htm", "30196-05.html", "30196-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(MOUENS_2ND_ORDER, 1L));
        assertThat(step()).isEqualTo(12);
    }

    @ParameterizedTest(name = "the last one: {0}")
    @CsvSource({"20145, 3287, 26, 28", "20158, 3288, 26, 29", "20553, 3289, 26, 29"})
    void groot_shouldAskForThirtyOfEachIngredient(int monster, int ingredient, int held, int afterOne) {
        play.startQuest(player, NAME, 6);
        bag.with(EGG, 30).with(VENOM, 30).with(BILE, 30).with(ingredient, held - 30);

        play.kill(player, monster);
        play.talk(player, GROOT);
        assertThat(bag.count(player, ingredient)).isEqualTo(afterOne);
        assertThat(step()).isEqualTo(6);
        play.kill(player, monster);
        assertThat(bag.count(player, ingredient)).isEqualTo(30);
        assertThat(step()).isEqualTo(7);
        play.talk(player, GROOT);
        play.talk(player, GROOT);

        assertThat(play.pagesOf(player)).containsExactly("30093-03.html", "30093-04.html", "30093-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(GROOTS_LETTER, 1L));
        assertThat(step()).isEqualTo(8);
    }

    @ParameterizedTest(name = "step {0}")
    @CsvSource({"3, 20780, 3290", "7, 20158, 3288", "11, 20551, 3291", "13, 20577, 3292"})
    void hunt_shouldGoOn_forWhoHasLostTheTrophies(int stepAfterTheHunt, int monster, int trophy) {
        play.startQuest(player, NAME, stepAfterTheHunt);

        play.kill(player, monster);

        assertThat(bag.content()).containsOnlyKeys(trophy);
        assertThat(step()).isEqualTo(stepAfterTheHunt);
    }

    @ParameterizedTest(name = "{0} calls {4}")
    @CsvSource({"20780, 2, 3290, 10, 20780, 1", "20145, 6, 3287, 30, 27088, 2", "20551, 10, 3291, 10, 27089, 2"})
    void monster_shouldSometimesCallHelp_untilTheTrophiesAreThere(
            int monster, int step, int trophy, int needed, int helper, int mostHelpers) {
        play.startQuest(player, NAME, step);
        bag.with(trophy, needed - 1);
        final Set<Integer> numbers = new HashSet<>();

        for (int i = 0; i < MANY; i++) {
            final int before = called.size();
            play.attack(player, play.npc(monster), false);
            numbers.add(called.size() - before);
        }
        assertThat(numbers).hasSize(mostHelpers + 1).contains(0, mostHelpers);
        assertThat(called).allSatisfy(npc -> {
            assertThat(npc.getId()).isEqualTo(helper);
            verify(ai).attack(npc, player);
        });

        called.clear();
        bag.with(trophy, 1);
        for (int i = 0; i < MANY; i++) {
            play.attack(player, play.npc(monster), false);
        }
        assertThat(called).isEmpty();
    }

    @Test
    void monster_shouldCallOnlyAtTheFirstHit() {
        play.startQuest(player, NAME, 6);
        final Attackable harpy = play.npc(HARPY);

        for (int i = 0; i < MANY; i++) {
            play.attack(player, harpy, false);
        }

        assertThat(called).hasSizeLessThanOrEqualTo(2);
    }

    @Test
    void helpers_shouldLeaveAfterTenMinutes_butNotTheDeadOnes() {
        play.startQuest(player, NAME, 6);
        for (int i = 0; i < MANY; i++) {
            play.attack(player, play.npc(HARPY), false);
        }
        final Npc dead = called.getFirst();
        when(dead.isDead()).thenReturn(true);
        final Npc alive = called.getLast();

        play.pass(Duration.ofMinutes(9));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofMinutes(1));

        verify(spawns).despawn(alive);
        verify(spawns, never()).despawn(dead);
    }

    @Test
    void ascalon_shouldPayOnce_forTheLetterOfMouen() {
        play.startQuest(player, NAME, 14);

        play.talk(player, ASCALON);
        assertThat(bag.content()).isEmpty();
        bag.with(MOUENS_LETTER, 1);
        play.talk(player, ASCALON);
        play.talk(player, ASCALON);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30624-17.html", "alreadycompleted.htm");
        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 229_764L).containsEntry(MARK, 1L);
        verify(quests, times(1)).rewardExperience(player, 1_270_742, 87_200);
    }

    @Test
    void mason_shouldSendHisLetterAgain_untilAscalonHasIt() {
        play.startQuest(player, NAME, 4);

        play.talk(player, MASON);
        play.click(player, ASCALON, "30624-10.html");
        play.talk(player, MASON);

        assertThat(bag.content()).isEqualTo(Map.of(3280, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30625-06.html", "30624-10.html", "30625-07.html");
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
