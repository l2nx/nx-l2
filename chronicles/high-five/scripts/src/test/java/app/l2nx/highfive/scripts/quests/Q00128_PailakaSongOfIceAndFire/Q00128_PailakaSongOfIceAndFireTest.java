/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00128_PailakaSongOfIceAndFire;

import static app.l2nx.highfive.scripts.quests.pailaka.PailakaStage.INSIDE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.pailaka.PailakaStage;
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
class Q00128_PailakaSongOfIceAndFireTest {
    private static final int ADLER = 32497;
    private static final int ADLER_INSIDE = 32510;
    private static final int SINAI = 32500;
    private static final int INSPECTOR = 32507;
    private static final int HILLAS = 18610;
    private static final int PAPION = 18609;
    private static final int KINSUS = 18608;
    private static final int GARGOS = 18607;
    private static final int ADIANTUM = 18620;
    private static final int SWORD = 13034;
    private static final int ENHANCED_SWORD = 13035;
    private static final int COMPLETE_SWORD = 13036;
    private static final int ESSENCE_OF_WATER = 13038;
    private static final int ESSENCE_OF_FIRE = 13039;
    private static final int RING = 13294;
    private static final int EARRING = 13293;
    private static final int ESCAPE = 736;

    private PailakaStage stage;

    @BeforeEach
    void setUp() {
        stage = new PailakaStage(
                43,
                Q00128_PailakaSongOfIceAndFire.class,
                on -> new Q00128_PailakaSongOfIceAndFire(on.reflections, on.quests, on.bag, on.spawns, on.casting));
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({
        "35, 32497-05.htm, 32497-05.htm",
        "36, 32497-01.htm, 32497-03.htm",
        "42, 32497-01.htm, 32497-03.htm",
        "43, 32497-06.htm, 32497-06.htm"
    })
    void adler_shouldSendLevels36To42(int level, String offer, String answer) {
        when(stage.player.getLevel()).thenReturn(level);

        stage.talk(ADLER);
        stage.click(ADLER, "32497-03.htm");

        assertThat(stage.pages()).containsExactly(offer, answer);
    }

    /** Each handover and each kill twice: the second time gives nothing. */
    @Test
    void sword_shouldGrowWithTheEssences_andStayInTheTemple() {
        when(stage.player.getLevel()).thenReturn(36);
        stage.click(ADLER, "32497-02.htm");
        stage.click(ADLER, "32497-03.htm");
        stage.talk(ADLER);
        stage.talk(SINAI);
        stage.click(SINAI, "32500-02.htm");
        stage.click(SINAI, "32500-03.htm");
        stage.click(SINAI, "32500-04.htm");
        stage.click(SINAI, "32500-05.htm");
        stage.clickTwice(SINAI, "32500-06.htm");
        assertHeldAt(2, Map.of(SWORD, 1L, 13130, 1L));
        stage.killTwice(HILLAS);
        assertHeldAt(3, Map.of(SWORD, 1L, 13131, 1L, ESSENCE_OF_WATER, 1L));
        stage.talk(INSPECTOR);
        stage.clickTwice(INSPECTOR, "32507-04.htm");
        assertHeldAt(4, Map.of(ENHANCED_SWORD, 1L, 13132, 1L));
        stage.killTwice(PAPION);
        assertHeldAt(5, Map.of(ENHANCED_SWORD, 1L, 13133, 1L));
        stage.killTwice(KINSUS);
        assertHeldAt(6, Map.of(ENHANCED_SWORD, 1L, 13134, 1L, ESSENCE_OF_FIRE, 1L));
        stage.talk(INSPECTOR);
        stage.click(INSPECTOR, "32507-07.htm");
        stage.clickTwice(INSPECTOR, "32507-08.htm");
        assertHeldAt(7, Map.of(COMPLETE_SWORD, 1L, 13135, 1L));
        stage.killTwice(GARGOS);
        assertHeldAt(8, Map.of(COMPLETE_SWORD, 1L, 13136, 1L));
        stage.killTwice(ADIANTUM);
        assertHeldAt(9, Map.of(COMPLETE_SWORD, 1L));
        stage.talk(ADLER_INSIDE);
        stage.clickTwice(ADLER_INSIDE, "32510-02.htm");
        stage.talk(ADLER_INSIDE);
        stage.talk(ADLER);

        assertThat(stage.isCompleted()).isTrue();
        // The end of the quest takes the sword, which the bag of the test does not know.
        assertThat(stage.bag.content()).isEqualTo(Map.of(COMPLETE_SWORD, 1L, RING, 1L, EARRING, 1L, ESCAPE, 1L));
        verify(stage.quests).rewardExperience(stage.player, 810_000, 50_000);
        verify(stage.casting).cast(any(), eq(stage.player), eq(new SkillHolder(5774, 1)));
        verify(stage.reflection).setDuration(300_000);
        assertThat(stage.pages())
                .containsExactly(
                        "32497-02.htm",
                        "32497-03.htm",
                        "32497-03.htm",
                        "32500-01.htm",
                        "32500-02.htm",
                        "32500-03.htm",
                        "32500-04.htm",
                        "32500-05.htm",
                        "32500-06.htm",
                        "32507-03.htm",
                        "32507-04.htm",
                        "32507-06.htm",
                        "32507-07.htm",
                        "32507-08.htm",
                        "32510-01.htm",
                        "32510-02.htm",
                        "32510-00.htm",
                        "32497-07.htm");
    }

    /** A new temple begins with Hillas, whatever the player has done in the one before. */
    @ParameterizedTest(name = "the death of {0}")
    @CsvSource({
        "18610, 18609, -53903, 181484, -4555, 30456",
        "18609, 18608, -61415, 181418, -4818, 63852",
        "18608, 18607, -61354, 183624, -4821, 63613",
        "18607, 18620, -53297, 185027, -4617, 1512"
    })
    void sprite_shouldCallTheNextOne_atEveryStep(int sprite, int next, int x, int y, int z, int heading) {
        for (int step = 1; step <= 9; step++) {
            stage.beginAt(step);
            stage.kill(sprite);

            verify(stage.spawns, times(step)).spawn(eq(next), eq(new Location(x, y, z, heading)), eq(INSIDE));
        }
    }

    @Test
    void adler_shouldComeAgain_whenThePlayerLeftWithoutAWordToHim() {
        stage.beginAt(7);
        stage.kill(ADIANTUM);
        verify(stage.spawns, never()).spawn(anyInt(), any(), anyInt());

        stage.beginAt(8);
        stage.kill(ADIANTUM);
        stage.kill(ADIANTUM);

        assertThat(stage.step()).isEqualTo(9);
        verify(stage.spawns, times(2))
                .spawn(eq(ADLER_INSIDE), eq(new Location(-53297, 185027, -4617, 33486)), eq(INSIDE));
    }

    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({
        "2, 32500, 13034, 32500-00.htm",
        "4, 32507, 13035, 32507-05.htm",
        "5, 32507, 13035, 32507-05.htm",
        "7, 32507, 13036, 32507-09.htm",
        "8, 32507, 13036, 32507-09.htm",
        "9, 32507, 13036, 32507-09.htm"
    })
    void lostSword_shouldComeBack_atItsStage(int step, int npc, int sword, String page) {
        stage.beginAt(step);

        stage.talkTwice(npc);

        assertHeldAt(step, Map.of(sword, 1L));
        assertThat(stage.pages()).containsExactly(page, page);
    }

    /** The essence is enough: the inspector hands over another sword. */
    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({"3, 32507-03.htm, 32507-04.htm, 13035", "6, 32507-06.htm, 32507-08.htm, 13036"})
    void inspector_shouldEnhanceTheSword_ofWhoHasLostIt(int step, String offer, String link, int sword) {
        stage.beginAt(step);

        stage.talk(INSPECTOR);
        stage.click(INSPECTOR, link);

        assertThat(stage.pages()).containsExactly(offer, link);
        assertThat(stage.bag.content()).containsEntry(sword, 1L);
        assertThat(stage.step()).isEqualTo(step + 1);
    }

    @ParameterizedTest(name = "the NPC {0} at the step {1}")
    @CsvSource({
        "32497, 1, 32497-03.htm",
        "32497, 2, 32497-00.htm",
        "32497, 9, 32497-00.htm",
        "32500, 3, 32500-00.htm",
        "32500, 9, 32500-00.htm",
        "32507, 1, 32507-01.htm",
        "32507, 2, 32507-02.htm",
        "32510, 8, noquest.htm"
    })
    void npc_shouldGiveNothing_whenNoSwordIsLostAtThem(int npc, int step, String page) {
        stage.beginAt(step);

        stage.talk(npc);

        assertHeldAt(step, Map.of());
        assertThat(stage.pages()).containsExactly(page);
    }

    @Test
    void farewell_shouldBeRefused_beforeAdiantumIsDead_andInTheOpenWorld() {
        stage.beginAt(8);
        stage.click(ADLER_INSIDE, "32510-02.htm");
        stage.beginAt(9);
        stage.play.click(stage.player, stage.play.npc(ADLER_INSIDE), "32510-02.htm");

        assertHeldAt(9, Map.of());
        verify(stage.quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(stage.pages()).containsExactly("noquest.htm");
    }

    @ParameterizedTest(name = "the sprite {0}")
    @ValueSource(ints = {HILLAS, PAPION, KINSUS, GARGOS, ADIANTUM})
    void sprite_shouldCountForTheKillerOnly(int sprite) {
        stage.beginAt(
                switch (sprite) {
                    case HILLAS -> 2;
                    case PAPION -> 4;
                    case KINSUS -> 5;
                    case GARGOS -> 7;
                    default -> 8;
                });
        final int step = stage.step();
        final Player stranger = stage.person();
        PailakaStage.formAParty(stranger, stage.player);

        stage.play.kill(stranger, stage.npc(sprite));

        assertHeldAt(step, Map.of());
        verifyNoInteractions(stage.spawns);
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        assertThat(stage.itemsOfTheQuest())
                .containsExactlyInAnyOrder(
                        13032,
                        13033,
                        SWORD,
                        ENHANCED_SWORD,
                        COMPLETE_SWORD,
                        ESSENCE_OF_WATER,
                        ESSENCE_OF_FIRE,
                        13040,
                        13041,
                        13130,
                        13131,
                        13132,
                        13133,
                        13134,
                        13135,
                        13136);
    }

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(stage.bag.content()).isEqualTo(held);
        assertThat(stage.step()).isEqualTo(step);
    }
}
