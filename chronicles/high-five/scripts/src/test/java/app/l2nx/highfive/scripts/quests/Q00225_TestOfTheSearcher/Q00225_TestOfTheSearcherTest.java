/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00225_TestOfTheSearcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00225_TestOfTheSearcherTest {
    private static final String NAME = "Q00225_TestOfTheSearcher";
    private static final int ALEX = 30291;
    private static final int TYRA = 30420;
    private static final int TREE = 30627;
    private static final int CHEST = 30628;
    private static final int LUTHER = 30690;
    private static final int LEIRYNN = 30728;
    private static final int BORYS = 30729;
    private static final int JAX = 30730;
    private static final int HANGMAN_TREE = 20144;
    private static final int SCAVENGER = 20551;
    private static final int FUNGUS = 20555;
    private static final int SHAMAN = 20781;
    private static final int BODYGUARD = 27092;
    private static final int KALKIS = 27093;
    private static final int LUTHERS_LETTER = 2784;
    private static final int TOTEM = 2787;
    private static final int FANG = 2789;
    private static final int REPORT = 2790;
    private static final int STRANGE_MAP = 2791;
    private static final int LAMBERTS_MAP = 2792;
    private static final int ALEXS_LETTER = 2793;
    private static final int ALEXS_ORDER = 2794;
    private static final int DUST = 2797;
    private static final int PIECE_OF_MAKEL = 2802;
    private static final int SOLTS_MAP = 2803;
    private static final int MAKELS_MAP = 2804;
    private static final int COMBINED_MAP = 2805;
    private static final int KEY = 2806;
    private static final int GOLD = 2807;
    private static final int RECOMMENDATION = 2808;
    private static final int MARK = 2809;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            called.add(npc);
            return npc;
        });
        play = new ScriptPlay(new Q00225_TestOfTheSearcher(quests, bag, spawns, ai, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({
        "WARRIOR, 39, 30690-01.html",
        "ROGUE, 38, 30690-02.html",
        "ROGUE, 39, 30690-03.htm",
        "ELVEN_SCOUT, 39, 30690-03.htm",
        "ASSASSIN, 39, 30690-03.htm",
        "SCAVENGER, 39, 30690-04.htm"
    })
    void luther_shouldAskForAScoutOfLevel39(PlayerClass playerClass, int level, String page) {
        be(playerClass, level);

        play.talk(player, LUTHER);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"SCAVENGER, 82", "ROGUE, 96"})
    void yes_shouldGiveTheLetterAndTheDiamonds(PlayerClass playerClass, long diamonds) {
        be(playerClass, 39);

        clickTwice(LUTHER, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(LUTHERS_LETTER, 1L, DIAMOND, diamonds));
        assertThat(play.pagesOf(player)).containsExactly("30690-05a.htm");
    }

    /** Every handover twice: the second time gives nothing. */
    @Test
    void errands_shouldLeadFromLutherToTheAgreementWithAlex() {
        startedAt(1);
        bag.with(LUTHERS_LETTER, 1);

        talkTwice(ALEX);
        talkTwice(LEIRYNN);
        kill(SHAMAN, 9);
        assertThat(step()).isEqualTo(3);
        play.talk(player, LEIRYNN);
        kill(SHAMAN, 2);
        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).containsEntry(TOTEM, 10L);
        assertThat(bag.chanceOf(TOTEM)).isEqualTo(1.0);
        talkTwice(LEIRYNN);
        assertThat(step()).isEqualTo(5);
        kill(KALKIS, 2);
        assertThat(bag.content()).containsEntry(FANG, 1L).containsEntry(STRANGE_MAP, 1L);
        assertThat(step()).isEqualTo(6);
        talkTwice(LEIRYNN);
        clickTwice(ALEX, "30291-07.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30291-01.html",
                        "30291-02.html",
                        "30728-01.html",
                        "30728-02.html",
                        "30728-02.html",
                        "30728-03.html",
                        "30728-04.html",
                        "30728-05.html",
                        "30728-06.html",
                        "30291-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(LAMBERTS_MAP, 1L, ALEXS_LETTER, 1L, ALEXS_ORDER, 1L));
        assertThat(step()).isEqualTo(8);
    }

    @ParameterizedTest(name = "without the item {0}")
    @CsvSource({"2790", "2791"})
    void alex_shouldAskForTheReportAndTheMap(int missing) {
        startedAt(7);
        bag.with(REPORT, 1).with(STRANGE_MAP, 1).takeAll(player, missing);

        play.click(player, ALEX, "30291-07.html");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).hasSize(1);
        assertThat(step()).isEqualTo(7);
    }

    @ParameterizedTest(name = "without the item {0}")
    @CsvSource({"2789", "2791"})
    void kalkis_shouldLeaveAgainWhatThePlayerHasLost(int missing) {
        startedAt(6);
        bag.with(FANG, 1).with(STRANGE_MAP, 1).takeAll(player, missing);

        play.kill(player, KALKIS);

        assertThat(bag.content()).isEqualTo(Map.of(FANG, 1L, STRANGE_MAP, 1L));
    }

    @Test
    void shaman_shouldBeGuardedOnce_againstAPlayerOnTheHunt() {
        startedAt(3);
        final Player other = player(12);
        play.startQuest(other, NAME, 2);
        final Attackable shaman = play.npc(SHAMAN);
        play.attack(other, shaman, false);
        assertThat(called).isEmpty();

        play.attack(player, shaman, false);
        play.attack(player, shaman, false);
        assertThat(called).extracting(Attackable::getId).containsExactly(BODYGUARD);
        verify(ai).attack(called.getFirst(), player);
        play.attack(player, play.npc(SHAMAN), true);
        assertThat(called).hasSize(2);
        when(called.getFirst().isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(called.get(1));
        verify(spawns, never()).despawn(called.getFirst());
    }

    @Test
    void wine_shouldLeadFromBorysToTheDiaryOfJax() {
        startedAt(8);
        bag.with(ALEXS_LETTER, 1);

        talkTwice(BORYS);
        clickTwice(TYRA, "30420-01a.html");
        kill(FUNGUS, 9);
        play.talk(player, TYRA);
        assertThat(step()).isEqualTo(10);
        kill(FUNGUS, 2);
        assertThat(step()).isEqualTo(11);
        assertThat(bag.content()).containsEntry(DUST, 10L);
        assertThat(bag.chanceOf(DUST)).isEqualTo(1.0);
        talkTwice(TYRA);
        talkTwice(BORYS);
        clickTwice(JAX, "30730-01d.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30729-01.html",
                        "30729-02.html",
                        "30420-01a.html",
                        "30420-02.html",
                        "30420-03.html",
                        "30420-04.html",
                        "30729-03.html",
                        "30729-04.html",
                        "30730-01d.html");
        assertThat(bag.content()).isEqualTo(Map.of(2800, 1L));
        assertThat(step()).isEqualTo(14);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20144, 2802, 0.5, 2804, 2803", "20551, 2801, 1.0, 2803, 2804"})
    void fourthPiece_shouldCompleteTheMap(int monster, int piece, double chance, int map, int otherMap) {
        startedAt(14);
        bag.with(otherMap, 1);

        kill(monster, 3);
        assertThat(bag.content()).isEqualTo(Map.of(otherMap, 1L, piece, 3L));
        assertThat(bag.chanceOf(piece)).isEqualTo(chance);
        assertThat(step()).isEqualTo(14);
        kill(monster, 2);

        assertThat(bag.content()).isEqualTo(Map.of(otherMap, 1L, map, 1L));
        assertThat(step()).isEqualTo(15);
    }

    @ParameterizedTest(name = "the map {0} is missing")
    @CsvSource({"2803, 20551", "2804, 20144"})
    void jax_shouldWaitForBothMaps_andMarkTheTree(int missing, int monster) {
        startedAt(14);
        bag.with(LAMBERTS_MAP, 1)
                .with(2800, 1)
                .with(SOLTS_MAP, 1)
                .with(MAKELS_MAP, 1)
                .takeAll(player, missing);

        play.talk(player, JAX);
        kill(monster, 4);
        talkTwice(JAX);

        assertThat(play.pagesOf(player)).containsExactly("30730-02.html", "30730-03.html", "30730-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(COMBINED_MAP, 1L));
        assertThat(step()).isEqualTo(16);
        verify(player.getPort())
                .emit(RadarChanged.builder()
                        .change(RadarChanged.Change.ARROW_SHOWN)
                        .x(10133)
                        .y(157155)
                        .z(-2383)
                        .build());
    }

    @Test
    void firstMap_shouldNotSendBackToJax() {
        startedAt(14);

        kill(SCAVENGER, 4);
        kill(HANGMAN_TREE, 3);

        assertThat(bag.content()).isEqualTo(Map.of(SOLTS_MAP, 1L, PIECE_OF_MAKEL, 3L));
        assertThat(step()).isEqualTo(14);
    }

    @Test
    void chest_shouldGiveTheGoldOnce_andThePayComesOnce() {
        startedAt(16);
        bag.with(COMBINED_MAP, 1).with(ALEXS_ORDER, 1);
        final Attackable tree = play.npc(TREE);

        play.talk(player, tree);
        play.click(player, tree, "30627-01a.html");
        play.click(player, tree, "30627-01a.html");
        play.talk(player, tree);
        assertThat(called).extracting(Attackable::getId).containsExactly(CHEST);
        assertThat(bag.content()).isEqualTo(Map.of(COMBINED_MAP, 1L, ALEXS_ORDER, 1L, KEY, 1L));
        assertThat(step()).isEqualTo(17);
        play.talk(player, ALEX);
        final Attackable chest = called.getFirst();
        play.talk(player, chest);
        play.click(player, chest, "30628-01a.html");
        verify(spawns).despawn(chest);
        play.click(player, chest, "30628-01a.html");
        assertThat(bag.content()).isEqualTo(Map.of(COMBINED_MAP, 1L, ALEXS_ORDER, 1L, GOLD, 20L));
        play.talk(player, tree);
        talkTwice(ALEX);
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION, 1L));
        talkTwice(LUTHER);

        assertThat(play.pagesOf(player).subList(0, 11))
                .containsExactly(
                        "30627-01.html",
                        "30627-01a.html",
                        "noquest.htm",
                        "noquest.htm",
                        "30291-10.html",
                        "30628-01.html",
                        "30628-01a.html",
                        "noquest.htm",
                        "30291-11.html",
                        "30291-12.html",
                        "30690-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION, 1L, MARK, 1L, ADENA, 161_806L));
        verify(quests).rewardExperience(player, 894_888, 61_408);
    }

    @Test
    void chest_shouldOpenOnlyForWhoHasDugItOut() {
        startedAt(16);
        play.click(player, TREE, "30627-01a.html");
        final Player other = player(12);
        play.startQuest(other, NAME, 17);

        play.talk(other, called.getFirst());
        play.click(other, called.getFirst(), "30628-01a.html");

        assertThat(play.pagesOf(other)).containsExactly("noquest.htm", "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(KEY, 1L));
        verify(spawns, never()).despawn(any());
    }

    @Test
    void chest_shouldBeDugOutAgain_onceTheFirstIsGone() {
        startedAt(16);
        final Attackable tree = play.npc(TREE);
        play.click(player, tree, "30627-01a.html");
        play.pass(Duration.ofSeconds(599));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        when(called.getFirst().isDecayed()).thenReturn(true);

        play.talk(player, tree);
        play.click(player, tree, "30627-01a.html");
        assertThat(called).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(KEY, 1L));
        play.click(player, called.get(1), "30628-01a.html");

        assertThat(bag.content()).isEqualTo(Map.of(GOLD, 20L));
        assertThat(step()).isEqualTo(18);
    }

    @Test
    void lostGold_shouldBeDugOutAgain() {
        startedAt(18);
        bag.with(GOLD, 5);
        final Attackable tree = play.npc(TREE);

        play.talk(player, ALEX);
        play.talk(player, tree);
        play.click(player, tree, "30627-01a.html");
        assertThat(step()).isEqualTo(17);
        play.click(player, called.getFirst(), "30628-01a.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30291-10.html", "30627-01.html", "30627-01a.html", "30628-01a.html");
        assertThat(bag.content()).isEqualTo(Map.of(GOLD, 20L));
        assertThat(step()).isEqualTo(18);
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void be(PlayerClass playerClass, int level) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
