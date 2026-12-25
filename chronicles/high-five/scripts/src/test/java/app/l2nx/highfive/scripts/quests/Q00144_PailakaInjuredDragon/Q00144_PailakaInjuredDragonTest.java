/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00144_PailakaInjuredDragon;

import static app.l2nx.highfive.scripts.quests.pailaka.PailakaStage.INSIDE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.interfaces.ILocational;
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
class Q00144_PailakaInjuredDragonTest {
    private static final int TEMPLATE = 45;
    private static final int SHAMAN = 32499;
    private static final int SUPPORTER = 32502;
    private static final int OFFICER = 32509;
    private static final int REWARDER = 32512;
    private static final int LATANA = 18660;
    private static final int SPEAR = 13052;
    private static final int ENHANCED_SPEAR = 13053;
    private static final int COMPLETE_SPEAR = 13054;
    private static final int FIRST_SCROLL = 13056;
    private static final int SECOND_SCROLL = 13057;
    private static final int SHIRT = 13296;
    private static final int ESCAPE = 736;
    private static final int[] BLESSINGS = {1086, 1204, 1059, 1085, 1078};

    private PailakaStage stage;

    @BeforeEach
    void setUp() {
        stage = new PailakaStage(
                TEMPLATE,
                Q00144_PailakaInjuredDragon.class,
                on -> new Q00144_PailakaInjuredDragon(on.reflections, on.quests, on.bag, on.smith, on.casting));
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({
        "72, 32499-03.htm, 32499-03.htm",
        "73, 32499-04.htm, 32499-07.html",
        "77, 32499-04.htm, 32499-07.html",
        "78, 32499-04z.htm, 32499-04z.htm"
    })
    void shaman_shouldSendLevels73To77(int level, String story, String answer) {
        when(stage.player.getLevel()).thenReturn(level);

        stage.talk(SHAMAN);
        stage.click(SHAMAN, "1");
        stage.click(SHAMAN, "start");

        assertThat(stage.pages()).containsExactly("32499-01.htm", story, answer);
    }

    /** Each handover and each kill twice: the second time gives nothing. */
    @Test
    void spear_shouldBeEnhancedTwice_andReturned() {
        when(stage.player.getLevel()).thenReturn(73);
        stage.click(SHAMAN, "1");
        stage.click(SHAMAN, "3249905");
        stage.click(SHAMAN, "2");
        stage.click(SHAMAN, "start");
        stage.click(SHAMAN, "3249908");
        stage.talk(SHAMAN);
        stage.click(SHAMAN, "3");
        stage.talk(SHAMAN);
        stage.talk(SUPPORTER);
        stage.click(SUPPORTER, "3250202");
        stage.click(SUPPORTER, "3250203");
        stage.click(SUPPORTER, "3250204");
        stage.clickTwice(SUPPORTER, "2");
        assertHeldAt(3, Map.of(SPEAR, 1L));
        stage.click(SUPPORTER, "3250207");
        stage.talk(SUPPORTER);
        stage.play.firstTalk(stage.player, stage.npc(OFFICER));
        stage.click(OFFICER, "1");
        stage.bag.with(FIRST_SCROLL, 1);
        stage.clickTwice(OFFICER, "1");
        assertHeldAt(3, Map.of(ENHANCED_SPEAR, 1L));
        stage.bag.with(SECOND_SCROLL, 1);
        stage.clickTwice(OFFICER, "1");
        assertHeldAt(3, Map.of(COMPLETE_SPEAR, 1L));
        stage.killTwice(LATANA);
        assertHeldAt(4, Map.of(COMPLETE_SPEAR, 1L));
        stage.play.firstTalk(stage.player, stage.npc(REWARDER));
        stage.clickTwice(REWARDER, "1");
        stage.play.firstTalk(stage.player, stage.npc(REWARDER));
        stage.talk(REWARDER);
        stage.talk(SHAMAN);

        assertThat(stage.isCompleted()).isTrue();
        // The end of the quest takes the spear, which the bag of the test does not know.
        assertThat(stage.bag.content()).isEqualTo(Map.of(COMPLETE_SPEAR, 1L, SHIRT, 1L, ESCAPE, 1L));
        verify(stage.quests).rewardExperience(stage.player, 28_000_000, 2_850_000);
        verifyCast(5774, 2);
        verify(stage.reflection).setDuration(PailakaStage.FINISH_MILLIS);
        assertThat(stage.pages())
                .containsExactly(
                        "32499-04.htm",
                        "32499-05.htm",
                        "32499-06.htm",
                        "32499-07.html",
                        "32499-08a.html",
                        "32499-08.html",
                        "32499-09.html",
                        "32499-10.html",
                        "32502-01.html",
                        "32502-02.html",
                        "32502-03.html",
                        "32502-04.html",
                        "32502-05.html",
                        "32502-07.html",
                        "32502-06.html",
                        "32509.html",
                        "32509-05.html",
                        "32509-02.html",
                        "32509-04.html",
                        "32509-03.html",
                        "32509-06.html",
                        "32512.html",
                        "32512-02z.html",
                        "32512-03.html",
                        "32512-02.html",
                        "32499-02.html");
    }

    @Test
    void shaman_shouldOpenANewPailaka() {
        stage.beginAt(1);

        stage.click(SHAMAN, "3");

        assertThat(stage.step()).isEqualTo(2);
        verify(stage.manager).createDynamicInstance(TEMPLATE);
        verifyArrival();
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {2, 3, 4})
    void shaman_shouldLeadBackIntoTheSamePailaka(int step) {
        final InstanceWorld world = mock(InstanceWorld.class);
        when(world.getTemplateId()).thenReturn(TEMPLATE);
        when(world.getInstanceId()).thenReturn(INSIDE);
        when(stage.manager.getPlayerWorld(stage.player)).thenReturn(world);
        stage.beginAt(step);

        stage.click(SHAMAN, "3");

        assertThat(stage.step()).isEqualTo(step);
        assertThat(stage.pages()).containsExactly("32499-11.html");
        verify(stage.manager, never()).createDynamicInstance(anyInt());
        verifyArrival();
    }

    @Test
    void shaman_shouldLetNobodyIn_withoutTheQuest() {
        stage.click(SHAMAN, "3");

        verify(stage.manager, never()).createDynamicInstance(anyInt());
    }

    @Test
    void lostPlainSpear_shouldComeBackFromTheSupporter() {
        stage.beginAt(3);

        stage.click(OFFICER, "1");
        assertHeldAt(3, Map.of());
        stage.talkTwice(SUPPORTER);

        assertHeldAt(3, Map.of(SPEAR, 1L));
        assertThat(stage.pages()).containsExactly("32509-01a.html", "32502-06.html", "32502-06.html");
    }

    @Test
    void lostEnhancedSpear_shouldComeBackFromTheOfficer_atItsStage() {
        stage.beginAt(3);
        stage.bag.with(SPEAR, 1).with(FIRST_SCROLL, 1);
        stage.click(OFFICER, "1");
        stage.bag.takeAll(stage.player, ENHANCED_SPEAR);

        stage.talk(SUPPORTER);
        assertHeldAt(3, Map.of());
        stage.clickTwice(OFFICER, "1");
        assertHeldAt(3, Map.of(ENHANCED_SPEAR, 1L));
        stage.bag.with(SECOND_SCROLL, 1);
        stage.click(OFFICER, "1");
        stage.bag.takeAll(stage.player, COMPLETE_SPEAR);
        stage.clickTwice(OFFICER, "1");

        assertHeldAt(3, Map.of(COMPLETE_SPEAR, 1L));
    }

    @ParameterizedTest(name = "the link {0}")
    @CsvSource({
        "-1, 1086, 2",
        "-2, 1204, 2",
        "-3, 1059, 3",
        "-4, 1085, 3",
        "-5, 1078, 6",
        "-6, 1068, 3",
        "-7, 1240, 3",
        "-8, 1077, 3",
        "-9, 1242, 3",
        "-10, 1062, 2",
        "-11, 1268, 4",
        "-12, 1045, 6"
    })
    void officer_shouldCastTheBlessingOfTheLink(String link, int skill, int level) {
        stage.beginAt(3);

        stage.click(OFFICER, link);

        verifyCast(skill, level);
        assertThat(stage.pages()).containsExactly("32509-98.html");
    }

    @Test
    void officer_shouldGrantFiveBlessings() {
        stage.beginAt(3);
        for (int blessing = 0; blessing < 4; blessing++) {
            when(stage.player.isAffectedBySkill(BLESSINGS[blessing])).thenReturn(true);
        }

        stage.click(OFFICER, "2");
        stage.click(OFFICER, "-5");
        when(stage.player.isAffectedBySkill(BLESSINGS[4])).thenReturn(true);
        stage.click(OFFICER, "-6");
        stage.click(OFFICER, "2");

        verifyCast(1078, 6);
        verify(stage.casting).cast(any(), any(), any());
        assertThat(stage.pages()).containsExactly("32509-99.html", "32509-97.html", "32509-96.html", "32509-96.html");
    }

    @Test
    void officer_shouldFinishOneBlessing_beforeTheNext() {
        stage.beginAt(3);
        final Attackable officer = stage.npc(OFFICER);
        when(officer.isCastingNow()).thenReturn(true);

        stage.play.click(stage.player, officer, "-1");

        verifyNoInteractions(stage.casting);
        assertThat(stage.pages()).containsExactly("32509-98.html");
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {2, 3})
    void reward_shouldBeRefused_beforeLatanaIsDefeated(int step) {
        stage.beginAt(step);

        stage.click(REWARDER, "1");

        assertHeldAt(step, Map.of());
        verify(stage.quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(stage.pages()).containsExactly("noquest.htm");
    }

    @Test
    void latana_shouldCountForTheKillerOnly_whoHasTheSpear() {
        stage.beginAt(3);
        final Player stranger = stage.person();
        PailakaStage.formAParty(stranger, stage.player);
        stage.play.kill(stranger, stage.npc(LATANA));
        assertThat(stage.step()).isEqualTo(3);

        stage.beginAt(2);
        stage.kill(LATANA);

        assertThat(stage.step()).isEqualTo(2);
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        assertThat(stage.itemsOfTheQuest())
                .containsExactlyInAnyOrder(
                        13032, 13033, SPEAR, ENHANCED_SPEAR, COMPLETE_SPEAR, 13055, FIRST_SCROLL, SECOND_SCROLL, 13058);
    }

    private void verifyArrival() {
        verify(stage.player)
                .teleToLocation(
                        argThat((ILocational place) ->
                                (place.getX() == 125738) && (place.getY() == -40933) && (place.getZ() == -3770)),
                        eq(INSIDE),
                        eq(0));
    }

    private void verifyCast(int skillId, int level) {
        verify(stage.casting).cast(any(), eq(stage.player), eq(new SkillHolder(skillId, level)));
    }

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(stage.bag.content()).isEqualTo(held);
        assertThat(stage.step()).isEqualTo(step);
    }
}
