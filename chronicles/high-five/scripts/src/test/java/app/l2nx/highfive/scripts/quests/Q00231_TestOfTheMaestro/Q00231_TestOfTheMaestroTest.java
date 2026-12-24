/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00231_TestOfTheMaestro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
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
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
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
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00231_TestOfTheMaestroTest {
    private static final String NAME = "Q00231_TestOfTheMaestro";
    private static final int LOCKIRIN = 30531;
    private static final int BALANKI = 30533;
    private static final int FILAUR = 30535;
    private static final int ARIN = 30536;
    private static final int TOMA = 30556;
    private static final int CROTO = 30671;
    private static final int DUBABAH = 30672;
    private static final int LORAIN = 30673;
    private static final int EVIL_EYE_LORD = 27133;
    private static final int KING_BUGBEAR = 20150;
    private static final int RECOMMENDATION_OF_BALANKI = 2864;
    private static final int RECOMMENDATION_OF_FILAUR = 2865;
    private static final int RECOMMENDATION_OF_ARIN = 2866;
    private static final int MARK = 2867;
    private static final int PROMISE = 2868;
    private static final int PAINT_OF_KAMURU = 2869;
    private static final int NECKLACE = 2870;
    private static final int PAINT_OF_THE_DEVICE = 2871;
    private static final int DEVICE = 2872;
    private static final int ARCHITECTURE = 2873;
    private static final int REPORT = 2874;
    private static final int LIST_OF_INGREDIENTS = 2875;
    private static final int NEEDLE = 2876;
    private static final int WEB = 2877;
    private static final int BLOOD = 2878;
    private static final int BROKEN_DEVICE = 2916;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final List<Npc> bugbears = new ArrayList<>();
    private final ScriptPlay play =
            new ScriptPlay(new Q00231_TestOfTheMaestro(quests, bag, ScriptPlay.timers(), spawns, ai, movements));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(eq(KING_BUGBEAR), any())).thenAnswer(_ -> {
            final Npc bugbear = play.npc(KING_BUGBEAR);
            bugbears.add(bugbear);
            return bugbear;
        });
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of the level {1}: {2}")
    @CsvSource({"ARTISAN, 39, 30531-03.htm", "ARTISAN, 38, 30531-01.html", "WARRIOR, 39, 30531-02.html"})
    void lockirin_shouldOfferTheTest_toArtisansFromLevel39(PlayerClass playerClass, int level, String page) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, LOCKIRIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void balanki_shouldRecommend_whoFindsTheNephewOfCroto() {
        started();

        play.kill(player, EVIL_EYE_LORD);
        play.talk(player, BALANKI);
        play.click(player, BALANKI, "30533-02.html");
        play.kill(player, EVIL_EYE_LORD);
        assertThat(bag.content()).isEmpty();
        play.talk(player, CROTO);
        play.click(player, CROTO, "30671-02.html");
        play.click(player, CROTO, "30671-02.html");
        play.talk(player, DUBABAH);
        play.talk(player, CROTO);
        assertThat(bag.content()).isEqualTo(Map.of(PAINT_OF_KAMURU, 1L));
        play.kill(player, EVIL_EYE_LORD);
        play.kill(player, EVIL_EYE_LORD);
        assertThat(bag.content()).isEqualTo(Map.of(PAINT_OF_KAMURU, 1L, NECKLACE, 1L));
        play.talk(player, CROTO);
        play.talk(player, CROTO);
        assertThat(bag.content()).isEqualTo(Map.of(PROMISE, 1L));
        play.talk(player, BALANKI);
        play.talk(player, BALANKI);
        play.click(player, BALANKI, "30533-02.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30533-01.html",
                        "30533-02.html",
                        "30671-01.html",
                        "30671-02.html",
                        "noquest.htm",
                        "30672-01.html",
                        "30671-03.html",
                        "30671-04.html",
                        "30671-05.html",
                        "30533-04.html",
                        "30533-05.html",
                        "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION_OF_BALANKI, 1L));
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void arin_shouldRecommend_whoBringsFiveDevices() {
        started();

        play.talk(player, ARIN);
        play.talk(player, ARIN);
        assertThat(bag.content()).isEqualTo(Map.of(PAINT_OF_THE_DEVICE, 1L));
        play.talk(player, TOMA);
        play.click(player, TOMA, "TELEPORT");
        play.click(player, TOMA, "TELEPORT");
        assertThat(bag.content()).isEqualTo(Map.of(BROKEN_DEVICE, 1L));
        play.talk(player, ARIN);
        play.talk(player, TOMA);
        play.talk(player, TOMA);
        assertThat(bag.content()).isEqualTo(Map.of(DEVICE, 5L));
        play.talk(player, ARIN);
        play.talk(player, ARIN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30536-01.html",
                        "30536-02.html",
                        "30556-01.html",
                        "30556-05.html",
                        "noquest.htm",
                        "30536-02.html",
                        "30556-06.html",
                        "30556-07.html",
                        "30536-03.html",
                        "30536-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION_OF_ARIN, 1L));
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void button_shouldLeadIntoAnAmbush() {
        started();
        play.talk(player, ARIN);

        play.click(player, TOMA, "TELEPORT");
        final ArgumentCaptor<Location> landing = ArgumentCaptor.forClass(Location.class);
        verify(movements).teleport(eq(player), landing.capture());
        assertThat(List.of(
                        landing.getValue().getX(),
                        landing.getValue().getY(),
                        landing.getValue().getZ()))
                .containsExactly(140_352, -194_133, -3_146);
        play.pass(Duration.ofMillis(4_900));
        assertThat(bugbears).isEmpty();
        play.pass(Duration.ofMillis(100));

        assertThat(bugbears).hasSize(3).allSatisfy(bugbear -> verify(ai).attack(bugbear, player));
        final Npc dead = bugbears.getFirst();
        when(dead.isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(bugbears.get(1));
        verify(spawns).despawn(bugbears.get(2));
        verify(spawns, never()).despawn(dead);
    }

    @ParameterizedTest(name = "the last ingredient: {1}")
    @CsvSource({"20229, 2876", "20233, 2877", "20225, 2878"})
    void filaur_shouldRecommend_whoBringsTheReport(int monster, int last) {
        started();

        play.talk(player, FILAUR);
        play.kill(player, monster);
        play.talk(player, FILAUR);
        assertThat(bag.content()).isEqualTo(Map.of(ARCHITECTURE, 1L));
        play.talk(player, LORAIN);
        assertThat(bag.content()).isEqualTo(Map.of(LIST_OF_INGREDIENTS, 1L));
        bag.with(NEEDLE, 10).with(WEB, 10).with(BLOOD, 10).with(last, -2);
        play.kill(player, monster);
        play.talk(player, LORAIN);
        play.click(player, LORAIN, "30673-04.html");
        assertThat(bag.count(player, last)).isEqualTo(9);
        play.talk(player, FILAUR);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(bag.count(player, last)).isEqualTo(10);
        assertThat(bag.chanceOf(last)).isEqualTo(1.0);
        play.talk(player, LORAIN);
        play.click(player, LORAIN, "30673-04.html");
        play.click(player, LORAIN, "30673-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(REPORT, 1L));
        play.talk(player, LORAIN);
        play.talk(player, FILAUR);
        play.talk(player, FILAUR);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30535-01.html",
                        "30535-02.html",
                        "30673-01.html",
                        "30673-02.html",
                        "noquest.htm",
                        "30535-02.html",
                        "30673-03.html",
                        "30673-04.html",
                        "noquest.htm",
                        "30673-05.html",
                        "30535-03.html",
                        "30535-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION_OF_FILAUR, 1L));
        assertThat(step()).isEqualTo(1);
    }

    @ParameterizedTest(name = "the last one: {2}")
    @CsvSource({"30533, 30535, 30536", "30535, 30536, 30533", "30536, 30533, 30535"})
    void lockirin_shouldPayOnce_forThreeRecommendations(int first, int second, int third) {
        started();

        runTheErrandFor(first);
        runTheErrandFor(second);
        play.talk(player, LOCKIRIN);
        assertThat(play.pagesOf(player)).last().isEqualTo("30531-05.html");
        assertThat(step()).isEqualTo(1);
        assertThat(bag.content()).hasSize(2);
        runTheErrandFor(third);
        assertThat(step()).isEqualTo(2);
        assertThat(bag.content())
                .isEqualTo(Map.of(
                        RECOMMENDATION_OF_BALANKI, 1L, RECOMMENDATION_OF_FILAUR, 1L, RECOMMENDATION_OF_ARIN, 1L));
        play.talk(player, LOCKIRIN);
        play.talk(player, LOCKIRIN);

        assertThat(play.pagesOf(player)).endsWith("30531-06.html", "alreadycompleted.htm");
        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 372_154L).containsEntry(MARK, 1L);
        verify(quests, times(1)).rewardExperience(player, 2_085_244, 141_240);
    }

    @Test
    void elders_shouldWait_untilTheErrandForAnotherIsDone() {
        started();
        play.click(player, BALANKI, "30533-02.html");

        play.talk(player, ARIN);
        play.talk(player, FILAUR);

        assertThat(play.pagesOf(player)).containsExactly("30533-02.html", "noquest.htm", "noquest.htm");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void errandForBalanki_shouldNotReplaceTheOneForArin() {
        started();
        play.talk(player, ARIN);

        play.click(player, BALANKI, "30533-02.html");
        play.talk(player, ARIN);

        assertThat(play.pagesOf(player)).containsExactly("30536-01.html", "noquest.htm", "30536-02.html");
    }

    /** Destroyed on the way: each giver gives it once more, and the errand ends as it should. */
    @Test
    void lostItems_shouldNotLockTheErrands() {
        started();

        play.talk(player, ARIN);
        bag.takeAll(player, PAINT_OF_THE_DEVICE);
        play.talk(player, ARIN);
        play.click(player, TOMA, "TELEPORT");
        bag.takeAll(player, BROKEN_DEVICE);
        play.talk(player, TOMA);
        play.talk(player, ARIN);
        bag.takeAll(player, RECOMMENDATION_OF_ARIN);
        play.talk(player, ARIN);
        play.talk(player, ARIN);
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION_OF_ARIN, 1L));

        play.talk(player, FILAUR);
        bag.takeAll(player, ARCHITECTURE);
        play.talk(player, FILAUR);
        play.talk(player, LORAIN);
        bag.takeAll(player, LIST_OF_INGREDIENTS);
        bag.with(NEEDLE, 10).with(WEB, 10).with(BLOOD, 10);
        play.click(player, LORAIN, "30673-04.html");
        bag.takeAll(player, REPORT);
        play.talk(player, LORAIN);
        play.talk(player, FILAUR);
        bag.takeAll(player, RECOMMENDATION_OF_FILAUR);
        play.talk(player, FILAUR);
        play.talk(player, FILAUR);
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION_OF_ARIN, 1L, RECOMMENDATION_OF_FILAUR, 1L));

        play.click(player, BALANKI, "30533-02.html");
        play.click(player, CROTO, "30671-02.html");
        bag.takeAll(player, PAINT_OF_KAMURU);
        play.kill(player, EVIL_EYE_LORD);
        play.talk(player, CROTO);
        bag.takeAll(player, PROMISE);
        play.talk(player, CROTO);
        play.talk(player, BALANKI);
        bag.takeAll(player, RECOMMENDATION_OF_BALANKI);
        play.talk(player, BALANKI);
        play.talk(player, BALANKI);

        assertThat(bag.content())
                .isEqualTo(Map.of(
                        RECOMMENDATION_OF_BALANKI, 1L, RECOMMENDATION_OF_FILAUR, 1L, RECOMMENDATION_OF_ARIN, 1L));
        assertThat(step()).isEqualTo(2);
    }

    private void runTheErrandFor(int elder) {
        switch (elder) {
            case BALANKI -> {
                play.click(player, BALANKI, "30533-02.html");
                play.click(player, CROTO, "30671-02.html");
                play.kill(player, EVIL_EYE_LORD);
                play.talk(player, CROTO);
            }
            case ARIN -> {
                play.talk(player, ARIN);
                play.click(player, TOMA, "TELEPORT");
                play.talk(player, TOMA);
            }
            case FILAUR -> {
                play.talk(player, FILAUR);
                play.talk(player, LORAIN);
                bag.with(NEEDLE, 10).with(WEB, 10).with(BLOOD, 10);
                play.click(player, LORAIN, "30673-04.html");
            }
            default -> throw new IllegalArgumentException("No elder " + elder);
        }
        play.talk(player, elder);
    }

    private void started() {
        play.startQuest(player, NAME, 1);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
