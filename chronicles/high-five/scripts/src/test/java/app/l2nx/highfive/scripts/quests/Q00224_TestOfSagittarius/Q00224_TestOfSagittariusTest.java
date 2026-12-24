/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00224_TestOfSagittarius;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00224_TestOfSagittariusTest {
    private static final String NAME = "Q00224_TestOfSagittarius";
    private static final int VOKIAN = 30514;
    private static final int HAMIL = 30626;
    private static final int BERNARD = 30702;
    private static final int GAUEN = 30717;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int KADESH = 27090;
    private static final int WOODEN_ARROW = 17;
    private static final int BOW = 3028;
    private static final int ANOTHER_BOW = 14;
    private static final int THIRD_LETTER = 3297;
    private static final int FIRST_RUNE = 3298;
    private static final int SECOND_RUNE = 3299;
    private static final int TALISMAN_OF_KADESH = 3300;
    private static final int TALISMAN_OF_SNAKE = 3301;
    private static final int[] MATERIALS = {3302, 3303, 3304, 3305};
    private static final int BLOOD = 3306;
    private static final int MARK = 3293;
    /** From here on the next lizardman always brings Kadesh. */
    private static final int ENOUGH_BLOOD = 30;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> called = new ArrayList<>();
    private final ScriptPlay play =
            new ScriptPlay(new Q00224_TestOfSagittarius(quests, bag, ScriptPlay.timers(), spawns));
    private final Player player = player(1);

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(eq(KADESH), any())).thenAnswer(_ -> {
            final Attackable kadesh = play.npc(KADESH);
            called.add(kadesh);
            return kadesh;
        });
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of the level {1}: {2}")
    @CsvSource({
        "ROGUE, 39, 30702-03.htm",
        "ELVEN_SCOUT, 39, 30702-03.htm",
        "ASSASSIN, 39, 30702-03.htm",
        "ROGUE, 38, 30702-01.html",
        "WARRIOR, 39, 30702-02.html"
    })
    void bernard_shouldOfferTheTest_toHisClassesFromLevel39(PlayerClass playerClass, int level, String page) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, BERNARD);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "step {0}: {2}")
    @CsvSource({
        "1, 30626, 30626-03.html, 3294, 3295",
        "2, 30653, 30653-02.html, 3295, 0",
        "5, 30514, 30514-02.html, 3296, 0"
    })
    void letter_shouldBeHandedOverOnce(int step, int npc, String page, int brought, int received) {
        play.startQuest(player, NAME, step);

        play.click(player, npc, page);
        assertThat(step()).isEqualTo(step);
        bag.with(brought, 1);
        play.click(player, npc, page);
        play.click(player, npc, page);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", page);
        assertThat(bag.content()).isEqualTo(received == 0 ? Map.of() : Map.of(received, 1L));
        assertThat(step()).isEqualTo(step + 1);
    }

    @ParameterizedTest(name = "{0} at the step {1} leaves {2}")
    @CsvSource({
        "20079, 3, 3298",
        "20080, 3, 3298",
        "20081, 3, 3298",
        "20082, 3, 3298",
        "20084, 3, 3298",
        "20086, 3, 3298",
        "20089, 3, 3298",
        "20090, 3, 3298",
        "20269, 6, 3299",
        "20270, 6, 3299",
        "20551, 10, 3302",
        "20230, 10, 3303",
        "20232, 10, 3303",
        "20234, 10, 3303",
        "20233, 10, 3304",
        "20563, 10, 3305",
        "20577, 13, 3306",
        "20578, 13, 3306",
        "20579, 13, 3306",
        "20580, 13, 3306",
        "20581, 13, 3306",
        "20582, 13, 3306"
    })
    void monster_shouldAlwaysLeaveOneTrophy(int monster, int step, int trophy) {
        play.startQuest(player, NAME, step);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        // Null for what is given without a roll.
        assertThat(bag.chanceOf(trophy)).isIn(null, 1.0);
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void hamil_shouldReadTenRunes_once() {
        play.startQuest(player, NAME, 3);
        bag.with(FIRST_RUNE, 8);

        play.kill(player, 20079);
        assertThat(step()).isEqualTo(3);
        play.kill(player, 20090);
        play.kill(player, 20090);
        assertThat(step()).isEqualTo(4);
        assertThat(bag.count(player, FIRST_RUNE)).isEqualTo(10);
        bag.with(FIRST_RUNE, -1);
        play.click(player, HAMIL, "30626-07.html");
        play.kill(player, 20079);
        play.talk(player, HAMIL);
        play.click(player, HAMIL, "30626-07.html");
        play.click(player, HAMIL, "30626-07.html");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30626-05.html", "30626-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(3296, 1L));
        assertThat(step()).isEqualTo(5);
    }

    @Test
    void talisman_shouldComeWithTheTenthRune_andAgainWhenItIsLost() {
        play.startQuest(player, NAME, 6);
        bag.with(SECOND_RUNE, 8);

        play.kill(player, BREKA_ORC_SHAMAN);
        assertThat(bag.content()).isEqualTo(Map.of(SECOND_RUNE, 9L));
        play.kill(player, BREKA_ORC_SHAMAN);
        play.kill(player, BREKA_ORC_SHAMAN);
        assertThat(bag.content()).isEqualTo(Map.of(SECOND_RUNE, 10L, TALISMAN_OF_SNAKE, 1L));
        assertThat(step()).isEqualTo(7);

        bag.takeAll(player, TALISMAN_OF_SNAKE);
        play.talk(player, VOKIAN);
        play.kill(player, BREKA_ORC_SHAMAN);
        play.talk(player, VOKIAN);
        play.talk(player, VOKIAN);
        play.talk(player, HAMIL);
        play.talk(player, HAMIL);

        assertThat(play.pagesOf(player))
                .containsExactly("30514-03.html", "30514-04.html", "30514-05.html", "30626-09.html", "30626-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(THIRD_LETTER, 1L));
        assertThat(step()).isEqualTo(9);
    }

    @ParameterizedTest(name = "the last one: {1}")
    @CsvSource({"20551, 3302", "20230, 3303", "20233, 3304", "20563, 3305"})
    void gauen_shouldRestoreTheBow_whenHeHasAllFourMaterials(int monster, int missing) {
        play.startQuest(player, NAME, 10);
        for (int material : MATERIALS) {
            if (material != missing) {
                bag.with(material, 1);
            }
        }

        play.talk(player, GAUEN);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(step()).isEqualTo(11);
        assertThat(bag.count(player, missing)).isOne();
        play.talk(player, GAUEN);
        play.talk(player, GAUEN);

        assertThat(play.pagesOf(player)).containsExactly("30717-03.html", "30717-02.html", "30717-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(BOW, 1L, WOODEN_ARROW, 10L));
        assertThat(step()).isEqualTo(12);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {12, 13, 14})
    void gauen_shouldRestoreTheBowAnew_whenItIsLost(int step) {
        play.startQuest(player, NAME, step);

        play.talk(player, GAUEN);

        assertThat(play.pagesOf(player)).containsExactly("30717-03.html");
        assertThat(step()).isEqualTo(10);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void gauen_shouldNotTakeAStepBack_whenKadeshIsDead() {
        play.startQuest(player, NAME, 14);
        bag.with(TALISMAN_OF_KADESH, 1);

        play.talk(player, GAUEN);

        assertThat(step()).isEqualTo(14);
    }

    @Test
    void kadesh_shouldNotComeForTenDropsOfBlood() {
        play.startQuest(player, NAME, 13);
        bag.with(BLOOD, 10);

        play.kill(player, LETO_LIZARDMAN);

        assertThat(called).isEmpty();
        assertThat(bag.content()).isEqualTo(Map.of(BLOOD, 11L));
    }

    @Test
    void kadesh_shouldComeForTheBlood() {
        callKadesh();

        assertThat(called).hasSize(1);
        assertThat(bag.content()).isEmpty();
        verify(player).tell(new SoundPlayed("ItemSound.quest_before_battle"));
    }

    @Test
    void kadesh_shouldComeBack_untilTheBowEndsHim() {
        callKadesh();

        killKadeshWith(ANOTHER_BOW, player);
        assertThat(called).hasSize(2);
        assertThat(step()).isEqualTo(13);
        assertThat(bag.content()).isEmpty();
        killKadeshWith(BOW, player);

        assertThat(called).hasSize(2);
        assertThat(step()).isEqualTo(14);
        assertThat(bag.content()).isEqualTo(Map.of(TALISMAN_OF_KADESH, 1L));
    }

    @Test
    void talisman_shouldGoToWhoCalledKadesh_whoeverOfThePartyKills() {
        final Player member = player(2);
        play.startQuest(member, NAME, 13);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(member, player)))
                .when(party)
                .collectMembers(any());
        when(member.getParty()).thenReturn(party);
        callKadesh();

        killKadeshWith(BOW, member);

        assertThat(step()).isEqualTo(14);
        assertThat(play.stepOf(member, NAME)).isEqualTo(13);
        assertThat(bag.content()).isEqualTo(Map.of(TALISMAN_OF_KADESH, 1L));
    }

    @Test
    void talisman_shouldNotGoToAStranger() {
        final Player stranger = player(2);
        play.startQuest(stranger, NAME, 13);
        callKadesh();

        killKadeshWith(BOW, stranger);

        assertThat(play.stepOf(stranger, NAME)).isEqualTo(13);
        assertThat(step()).isEqualTo(13);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void kadesh_shouldLeaveAfterFiveMinutes() {
        callKadesh();

        play.pass(Duration.ofSeconds(299));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(called.getFirst());
    }

    @Test
    void kadesh_shouldCount_whenHeDiesInHisLastSeconds() {
        callKadesh();
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(5));
        verify(spawns, never()).despawn(any());
        killKadeshWith(BOW, player);

        assertThat(step()).isEqualTo(14);
    }

    @Test
    void kadesh_shouldBeHuntedAgain_whenHisTalismanIsLost() {
        play.startQuest(player, NAME, 14);
        bag.with(BLOOD, ENOUGH_BLOOD);

        play.talk(player, HAMIL);
        play.kill(player, LETO_LIZARDMAN);
        killKadeshWith(BOW, player);

        assertThat(play.pagesOf(player)).containsExactly("30626-12.html");
        assertThat(bag.content()).isEqualTo(Map.of(TALISMAN_OF_KADESH, 1L));
        assertThat(step()).isEqualTo(14);
    }

    @Test
    void hamil_shouldPayOnce_forTheTalisman() {
        play.startQuest(player, NAME, 14);
        bag.with(TALISMAN_OF_KADESH, 1);

        play.talk(player, HAMIL);
        play.talk(player, HAMIL);

        assertThat(play.pagesOf(player)).containsExactly("30626-13.html", "noquest.htm");
        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 161_806L).containsEntry(MARK, 1L);
        verify(quests, times(1)).rewardExperience(player, 894_888, 61_408);
    }

    private void callKadesh() {
        play.startQuest(player, NAME, 13);
        bag.with(BLOOD, ENOUGH_BLOOD);
        play.kill(player, LETO_LIZARDMAN);
    }

    private void killKadeshWith(int weapon, Player killer) {
        final Attackable kadesh = called.getLast();
        when(kadesh.getKillingBlowWeapon()).thenReturn(weapon);
        play.kill(killer, kadesh);
    }

    private Player player(int id) {
        final Player created = play.player();
        when(created.getObjectId()).thenReturn(id);
        return created;
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
