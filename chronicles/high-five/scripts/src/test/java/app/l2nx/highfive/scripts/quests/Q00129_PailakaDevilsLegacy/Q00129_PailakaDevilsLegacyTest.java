/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00129_PailakaDevilsLegacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
class Q00129_PailakaDevilsLegacyTest {
    private static final int SURVIVOR = 32498;
    private static final int SUPPORTER = 32501;
    private static final int SMITH = 32508;
    private static final int REWARDER = 32511;
    private static final int KAMS = 18629;
    private static final int ALKASO = 18631;
    private static final int LEMATAN = 18633;
    private static final int SWORD = 13042;
    private static final int ENHANCED_SWORD = 13043;
    private static final int COMPLETE_SWORD = 13044;
    private static final int FIRST_SCROLL = 13046;
    private static final int SECOND_SCROLL = 13047;
    private static final int BRACELET = 13295;
    private static final int ESCAPE = 736;

    private PailakaStage stage;

    @BeforeEach
    void setUp() {
        stage = new PailakaStage(
                44,
                Q00129_PailakaDevilsLegacy.class,
                on -> new Q00129_PailakaDevilsLegacy(on.reflections, on.quests, on.bag, on.smith, on.casting));
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({
        "60, 32498-11.htm, 32498-11.htm",
        "61, 32498-01.htm, 32498-05.htm",
        "67, 32498-01.htm, 32498-05.htm",
        "68, 32498-12.htm, 32498-12.htm"
    })
    void survivor_shouldSendLevels61To67(int level, String offer, String answer) {
        when(stage.player.getLevel()).thenReturn(level);

        stage.talk(SURVIVOR);
        stage.click(SURVIVOR, "32498-05.htm");

        assertThat(stage.pages()).containsExactly(offer, answer);
    }

    /** Each handover and each kill twice: the second time gives nothing. */
    @Test
    void sword_shouldBeEnhancedTwice_andReturned() {
        when(stage.player.getLevel()).thenReturn(61);
        stage.click(SURVIVOR, "32498-02.htm");
        stage.click(SURVIVOR, "32498-03.htm");
        stage.click(SURVIVOR, "32498-04.htm");
        stage.click(SURVIVOR, "32498-05.htm");
        stage.talk(SURVIVOR);
        // The link into Pailaka belongs to the instance script, which sets the second step.
        stage.advanceTo(2);
        stage.talk(SURVIVOR);
        stage.talk(SUPPORTER);
        stage.click(SUPPORTER, "32501-02.htm");
        stage.clickTwice(SUPPORTER, "32501-03.htm");
        assertHeldAt(3, Map.of(SWORD, 1L));
        stage.click(SUPPORTER, "32501-04.htm");
        stage.talk(SMITH);
        stage.killTwice(ALKASO);
        assertHeldAt(3, Map.of(SWORD, 1L));
        stage.killTwice(KAMS);
        assertHeldAt(3, Map.of(SWORD, 1L, FIRST_SCROLL, 1L));
        stage.talkTwice(SMITH);
        assertHeldAt(3, Map.of(ENHANCED_SWORD, 1L));
        stage.killTwice(KAMS);
        stage.killTwice(ALKASO);
        assertHeldAt(3, Map.of(ENHANCED_SWORD, 1L, SECOND_SCROLL, 1L));
        stage.talkTwice(SMITH);
        stage.kill(KAMS);
        stage.kill(ALKASO);
        assertHeldAt(3, Map.of(COMPLETE_SWORD, 1L));
        stage.killTwice(LEMATAN);
        assertHeldAt(4, Map.of(COMPLETE_SWORD, 1L));
        stage.play.firstTalk(stage.player, stage.npc(REWARDER));
        stage.talkTwice(REWARDER);
        stage.play.firstTalk(stage.player, stage.npc(REWARDER));
        stage.talk(SURVIVOR);

        assertThat(stage.isCompleted()).isTrue();
        // The end of the quest takes the sword, which the bag of the test does not know.
        assertThat(stage.bag.content()).isEqualTo(Map.of(COMPLETE_SWORD, 1L, ESCAPE, 1L));
        verify(stage.bag).reward(stage.player, BRACELET, 1);
        verify(stage.quests).rewardExperience(stage.player, 10_800_000, 950_000);
        verify(stage.casting).cast(any(), eq(stage.player), eq(new SkillHolder(5774, 2)));
        verify(stage.reflection).setDuration(300_000);
        assertThat(stage.pages())
                .containsExactly(
                        "32498-02.htm",
                        "32498-03.htm",
                        "32498-04.htm",
                        "32498-05.htm",
                        "32498-06.htm",
                        "32498-08.htm",
                        "32501-01.htm",
                        "32501-02.htm",
                        "32501-03.htm",
                        "32501-04.htm",
                        "32508-02.htm",
                        "32508-03.htm",
                        "32508-04.htm",
                        "32508-05.htm",
                        "32508-06.htm",
                        "32511.htm",
                        "32511-01.htm",
                        "32511-03.htm",
                        "32511-03.htm",
                        "32498-10.htm");
    }

    @Test
    void lostPlainSword_shouldComeBackFromTheSupporter_andNotFromTheSmith() {
        stage.beginAt(3);

        stage.talk(SMITH);
        assertHeldAt(3, Map.of());
        stage.talkTwice(SUPPORTER);

        assertHeldAt(3, Map.of(SWORD, 1L));
        assertThat(stage.pages()).containsExactly("32508-00.htm", "32501-04.htm", "32501-04.htm");
    }

    @Test
    void lostEnhancedSword_shouldComeBackFromTheSmith_andNotFromTheSupporter() {
        enhanceOnce();
        stage.bag.takeAll(stage.player, ENHANCED_SWORD);

        stage.talk(SUPPORTER);
        assertHeldAt(3, Map.of());
        stage.talkTwice(SMITH);

        assertHeldAt(3, Map.of(ENHANCED_SWORD, 1L));
        assertThat(stage.pages()).containsExactly("32508-03.htm", "32501-04.htm", "32508-04.htm", "32508-04.htm");
    }

    @Test
    void lostEnhancedSword_shouldNotKeepTheSmithFromUsingTheSecondScroll() {
        enhanceOnce();
        stage.bag.takeAll(stage.player, ENHANCED_SWORD);

        stage.kill(ALKASO);
        stage.talk(SMITH);

        assertHeldAt(3, Map.of(COMPLETE_SWORD, 1L));
    }

    @Test
    void lostCompleteSword_shouldComeBackFromTheSmith() {
        enhanceOnce();
        stage.kill(ALKASO);
        stage.talk(SMITH);
        stage.bag.takeAll(stage.player, COMPLETE_SWORD);

        stage.talk(SUPPORTER);
        assertHeldAt(3, Map.of());
        stage.talkTwice(SMITH);

        assertHeldAt(3, Map.of(COMPLETE_SWORD, 1L));
    }

    /** Who was on the old quest has the sword and the step, and no stage was written down. */
    @ParameterizedTest(name = "with the sword {0}")
    @CsvSource({"13042, 18629, 13046, 32508-02.htm", "13043, 18631, 13047, 32508-04.htm"})
    void stage_shouldBeReadFromTheSword(int sword, int pirate, int scroll, String page) {
        stage.beginAt(3);
        stage.bag.with(sword, 1);

        stage.talk(SMITH);
        stage.kill(pirate);

        assertHeldAt(3, Map.of(sword, 1L, scroll, 1L));
        assertThat(stage.pages()).containsExactly(page);
    }

    @Test
    void sword_shouldBeWonAgain_whenTheQuestWasGivenUp() {
        when(stage.player.getLevel()).thenReturn(61);
        enhanceOnce();
        stage.giveUp();
        stage.bag.takeAll(stage.player, ENHANCED_SWORD);

        stage.talk(SURVIVOR);
        stage.click(SURVIVOR, "32498-05.htm");
        stage.advanceTo(2);
        stage.click(SUPPORTER, "32501-03.htm");
        stage.talk(SMITH);

        assertHeldAt(3, Map.of(SWORD, 1L));
        assertThat(stage.pages())
                .containsExactly("32508-03.htm", "32498-01.htm", "32498-05.htm", "32501-03.htm", "32508-02.htm");
    }

    @Test
    void summon_shouldBeDismissed_beforeTheSwordIsEnhancedOrReturned() {
        when(stage.player.hasSummon()).thenReturn(true);
        stage.beginAt(4);
        stage.bag.with(SWORD, 1).with(FIRST_SCROLL, 1);

        stage.talk(SMITH);
        stage.talk(REWARDER);

        assertHeldAt(4, Map.of(SWORD, 1L, FIRST_SCROLL, 1L));
        assertThat(stage.pages()).containsExactly("32508-07.htm", "32511-02.htm");
    }

    /** He appears only when Lematan is dead: also for who never asked for the sword. */
    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {2, 3, 4})
    void reward_shouldBePaid_toWhoeverFindsTheAdventurer(int step) {
        stage.beginAt(step);

        stage.talkTwice(REWARDER);

        assertThat(stage.isCompleted()).isTrue();
        verify(stage.quests).rewardExperience(stage.player, 10_800_000, 950_000);
        assertThat(stage.bag.content()).isEqualTo(Map.of(ESCAPE, 1L));
    }

    @Test
    void reward_shouldNotBePaid_inTheOpenWorld() {
        stage.beginAt(4);

        stage.play.talk(stage.player, stage.play.npc(REWARDER));

        assertHeldAt(4, Map.of());
        verify(stage.quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(stage.pages()).containsExactly("noquest.htm");
    }

    @ParameterizedTest(name = "the pirate {0}")
    @ValueSource(ints = {KAMS, ALKASO, LEMATAN})
    void pirate_shouldCountForTheKillerOnly(int pirate) {
        stage.beginAt(3);
        stage.bag.with(pirate == ALKASO ? ENHANCED_SWORD : SWORD, 1);
        final Map<Integer, Long> held = stage.bag.content();
        final Player stranger = stage.person();
        PailakaStage.formAParty(stranger, stage.player);

        stage.play.kill(stranger, stage.npc(pirate));

        assertHeldAt(3, held);
    }

    @ParameterizedTest(name = "the pirate {0}")
    @ValueSource(ints = {KAMS, LEMATAN})
    void pirate_shouldNotCount_beforeTheSwordIsTaken(int pirate) {
        stage.beginAt(2);

        stage.kill(pirate);

        assertHeldAt(2, Map.of());
    }

    @ParameterizedTest(name = "the NPC {0}")
    @ValueSource(ints = {SURVIVOR, SUPPORTER, SMITH, REWARDER})
    void npc_shouldGreetAStranger_withTheirOwnPage(int npc) {
        stage.play.firstTalk(stage.player, stage.npc(npc));

        assertThat(stage.pages()).containsExactly(npc + ".htm");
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
                        FIRST_SCROLL,
                        SECOND_SCROLL,
                        13048,
                        13049,
                        13059,
                        13150);
    }

    private void enhanceOnce() {
        stage.beginAt(3);
        stage.bag.with(SWORD, 1).with(FIRST_SCROLL, 1);
        stage.talk(SMITH);
    }

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(stage.bag.content()).isEqualTo(held);
        assertThat(stage.step()).isEqualTo(step);
    }
}
