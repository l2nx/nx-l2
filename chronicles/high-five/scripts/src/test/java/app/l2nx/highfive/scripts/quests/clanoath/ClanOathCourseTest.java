/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.clanoath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00118_ToLeadAndBeLed.Q00118_ToLeadAndBeLed;
import app.l2nx.highfive.scripts.quests.Q00123_TheLeaderAndTheFollower.Q00123_TheLeaderAndTheFollower;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanOathCourseTest {
    private static final String LEAD = "Q00118_ToLeadAndBeLed";
    private static final String FOLLOW = "Q00123_TheLeaderAndTheFollower";
    private static final int PINTER = 30298;
    private static final int NEWYEAR = 31961;
    private static final int CRYSTAL_D = 1458;
    private static final int BLOOD = 8062;
    private static final int LEG = 8063;
    private static final int LIZARDMAN = 20919;
    private static final int ARANEID = 20927;
    private static final int FAR_AWAY = 100_000;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final Clan clan = mock(Clan.class);
    private final ClanMember academic = mock(ClanMember.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player apprentice;
    private Player sponsor;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class);
        play(lead(), follow());
    }

    private Script lead() {
        return new Q00118_ToLeadAndBeLed(new ClanOathCourse(quests, bag));
    }

    private Script follow() {
        return new Q00123_TheLeaderAndTheFollower(new ClanOathCourse(quests, bag));
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    /** Each of the two asks for the other. */
    private void play(Script quest, Script other) {
        play = new ScriptPlay(quest);
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(other));
        apprentice = member(11);
        sponsor = member(12);
        when(clan.getClanMember(11)).thenReturn(academic);
        when(academic.getPledgeType()).thenReturn(-1);
        when(academic.getSponsor()).thenReturn(12);
        final ClanMember patron = mock(ClanMember.class);
        when(clan.getClanMember(12)).thenReturn(patron);
        when(patron.getApprentice()).thenReturn(11);
    }

    private Player member(int handle) {
        final Player member = play.player();
        when(member.getObjectId()).thenReturn(handle);
        when(member.getLevel()).thenReturn(19);
        when(member.getClan()).thenReturn(clan);
        world.when(() -> World.getPlayer(handle)).thenReturn(member);
        return member;
    }

    @ParameterizedTest(name = "level {0}, unit {1}, sponsor {2}")
    @CsvSource({
        "19, -1, 12, 30298-01.htm",
        "18, -1, 12, 30298-02.htm",
        "19, 0, 12, 30298-02.htm",
        "19, -1, 0, 30298-02.htm"
    })
    void smith_shouldAskForASponsoredMemberOfTheAcademy(int level, int unit, int sponsorId, String page) {
        when(apprentice.getLevel()).thenReturn(level);
        when(academic.getPledgeType()).thenReturn(unit);
        when(academic.getSponsor()).thenReturn(sponsorId);

        play.talk(apprentice, PINTER);

        assertThat(play.pagesOf(apprentice)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}: {1} crystals")
    @CsvSource({
        "05d, 922, 3, 11, 7851, 7852, 7853",
        "05e, 771, 4, 11a, 7854, 7855, 7856",
        "05f, 771, 5, 11a, 7857, 7858, 7859"
    })
    void armor_shouldBePaidByTheSponsor_andEarnedByTheApprentice(
            String choice, int crystals, int step, String tooFew, int first, int second, int third) {
        play.click(apprentice, PINTER, "30298-03.htm");
        bag.with(BLOOD, 9);
        play.click(apprentice, PINTER, "30298-" + choice + ".html");
        assertThat(step()).isEqualTo(1);
        play.kill(apprentice, LIZARDMAN);
        assertThat(step()).isEqualTo(2);
        play.click(apprentice, PINTER, "30298-" + choice + ".html");
        assertThat(step()).isEqualTo(step);

        bag.with(CRYSTAL_D, crystals - 1);
        play.talk(sponsor, PINTER);
        play.click(sponsor, PINTER, "30298-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL_D, crystals - 1L));
        bag.with(CRYSTAL_D, 1);
        play.click(sponsor, PINTER, "30298-10.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(6);
        play.talk(apprentice, PINTER);
        bag.with(LEG, 7);
        play.talk(apprentice, PINTER);
        play.kill(apprentice, ARANEID);
        assertThat(step()).isEqualTo(8);
        play.talk(apprentice, PINTER);
        play.talk(apprentice, PINTER);

        assertThat(play.pagesOf(sponsor))
                .containsExactly("30298-08.html", "30298-" + tooFew + ".html", "30298-10.html");
        assertThat(play.pagesOf(apprentice))
                .containsExactly(
                        "30298-03.htm",
                        "noquest.htm",
                        "30298-" + choice + ".html",
                        "30298-15.html",
                        "30298-16.html",
                        "30298-17.html",
                        "alreadycompleted.htm");
        // The end of the quest takes the legs from the real inventory, the bag keeps them.
        assertThat(bag.content()).isEqualTo(Map.of(LEG, 8L, 7850, 1L, first, 1L, second, 1L, third, 1L));
    }

    /** No step is paid for that the apprentice has already made. */
    @ParameterizedTest(name = "the apprentice at step {0}")
    @CsvSource({
        "1, 30298-14.html, 30298-02.htm",
        "2, 30298-14.html, 30298-02.htm",
        "6, 30298-12.html, 30298-12.html",
        "7, 30298-14.html, 30298-02.htm",
        "8, 30298-14.html, 30298-02.htm"
    })
    void crystals_shouldStayWithTheSponsor_whenTheApprenticeNeedsNone(int step, String answer, String talk) {
        play.startQuest(apprentice, LEAD, step);
        bag.with(CRYSTAL_D, 922);

        play.click(sponsor, PINTER, "30298-10.html");
        play.talk(sponsor, PINTER);

        assertThat(play.pagesOf(sponsor)).containsExactly(answer, talk);
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL_D, 922L));
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void sponsor_shouldBringTheApprentice() {
        play.startQuest(apprentice, LEAD, 3);
        bag.with(CRYSTAL_D, 922);
        when(apprentice.getX()).thenReturn(FAR_AWAY);

        play.talk(sponsor, PINTER);
        play.click(sponsor, PINTER, "30298-10.html");

        assertThat(play.pagesOf(sponsor)).containsExactly("30298-09.html", "30298-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL_D, 922L));
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void sponsor_shouldAlsoHelp_whoHasWornTheArmorBefore() {
        play.startQuest(apprentice, LEAD, 3);
        play.finishQuest(sponsor, LEAD);

        play.talk(sponsor, PINTER);

        assertThat(play.pagesOf(sponsor)).containsExactly("30298-08.html");
    }

    @ParameterizedTest(name = "the sponsor at step {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void sponsor_shouldPayForTheApprentice_beforeTheirOwnStep(int step) {
        play.startQuest(apprentice, LEAD, 3);
        play.startQuest(sponsor, LEAD, step);
        bag.with(CRYSTAL_D, 922);

        play.talk(sponsor, PINTER);
        play.click(sponsor, PINTER, "30298-10.html");

        assertThat(play.pagesOf(sponsor)).containsExactly("30298-08.html", "30298-10.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(6);
        assertThat(play.stepOf(sponsor, LEAD)).isEqualTo(step);
    }

    @ParameterizedTest(name = "the sponsor at step {0}")
    @CsvSource({"1, 30298-04.html", "3, 30298-06a.html", "6, 30298-15.html", "8, 30298-17.html"})
    void sponsor_shouldGoOnWithTheirOwnStep_whileTheApprenticeIsAway(int step, String page) {
        play.startQuest(apprentice, LEAD, 3);
        when(apprentice.getX()).thenReturn(FAR_AWAY);
        play.startQuest(sponsor, LEAD, step);
        WorldLoopExtension.runInPass(
                () -> quests.of(sponsor, Q00118_ToLeadAndBeLed.class).set(QuestCounter.named("chosenArmor"), 1));
        bag.with(LEG, 8);

        play.talk(sponsor, PINTER);

        assertThat(play.pagesOf(sponsor)).containsExactly(page);
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void sponsor_shouldGoOnWithTheirOwnStep_whenTheApprenticeNeedsNobody() {
        play.startQuest(apprentice, LEAD, 7);
        play.startQuest(sponsor, LEAD, 8);

        play.talk(sponsor, PINTER);

        assertThat(play.pagesOf(sponsor)).containsExactly("30298-16.html");
    }

    @Test
    void sponsor_shouldBeTalkedToAsAnybody_whileThereIsNobodyToHelp() {
        play.startQuest(apprentice, LEAD, 3);
        world.when(() -> World.getPlayer(11)).thenReturn(null);

        play.talk(sponsor, PINTER);
        play.finishQuest(sponsor, LEAD);
        play.talk(sponsor, PINTER);
        play.click(sponsor, PINTER, "30298-10.html");

        assertThat(play.pagesOf(sponsor)).containsExactly("30298-02.htm", "alreadycompleted.htm", "30298-14.html");
    }

    @Test
    void crystals_shouldBeTakenFromTheSponsorOnly() {
        play.startQuest(apprentice, LEAD, 3);
        bag.with(CRYSTAL_D, 922);
        final Player stranger = member(13);

        play.click(stranger, PINTER, "30298-10.html");
        play.click(apprentice, PINTER, "30298-10.html");

        assertThat(play.pagesOf(stranger)).containsExactly("30298-14.html");
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL_D, 922L));
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({
        "05d, 30298-06.html, 30298-06a.html",
        "05e, 30298-06d.html, 30298-06b.html",
        "05f, 30298-06e.html, 30298-06c.html"
    })
    void smith_shouldAskForTheSponsor(String choice, String away, String without) {
        play.startQuest(apprentice, LEAD, 2);
        bag.with(BLOOD, 10);
        play.click(apprentice, PINTER, "30298-" + choice + ".html");

        play.talk(apprentice, PINTER);
        when(sponsor.getX()).thenReturn(FAR_AWAY);
        play.talk(apprentice, PINTER);
        when(academic.getSponsor()).thenReturn(0);
        play.talk(apprentice, PINTER);

        assertThat(play.pagesOf(apprentice))
                .containsExactly("30298-" + choice + ".html", "30298-07.html", away, without);
    }

    @Test
    void leg_shouldWantTheSponsorToLookOn() {
        play.startQuest(apprentice, LEAD, 7);

        when(sponsor.getX()).thenReturn(FAR_AWAY);
        play.kill(apprentice, ARANEID);
        assertThat(bag.content()).isEmpty();
        when(sponsor.getX()).thenReturn(0);
        play.kill(apprentice, ARANEID);

        assertThat(bag.content()).isEqualTo(Map.of(LEG, 1L));
        assertThat(bag.chanceOf(LEG)).isEqualTo(1.0);
        assertThat(step()).isEqualTo(7);
    }

    @Test
    void smith_shouldTurnAway_whoHasTakenTheOtherQuest() {
        play.startQuest(apprentice, FOLLOW, 1);
        play.talk(apprentice, PINTER);
        play.finishQuest(apprentice, FOLLOW);
        play.talk(apprentice, PINTER);

        assertThat(play.pagesOf(apprentice)).containsExactly("30298-02b.html", "30298-02a.htm");
    }

    @Test
    void newyear_shouldTakeTheSameCourse_withHisOwnMonsters() {
        play.close();
        play(follow(), lead());
        play.startQuest(apprentice, LEAD, 1);
        play.talk(apprentice, NEWYEAR);
        play.finishQuest(apprentice, LEAD);
        play.talk(apprentice, NEWYEAR);

        play.startQuest(apprentice, FOLLOW, 1);
        play.kill(apprentice, 27321);
        play.startQuest(apprentice, FOLLOW, 7);
        play.kill(apprentice, 27322);

        assertThat(play.pagesOf(apprentice)).containsExactly("31961-02b.htm", "31961-02a.html");
        assertThat(bag.content()).isEqualTo(Map.of(8549, 1L, 8550, 1L));
        assertThat(bag.chanceOf(8549)).isEqualTo(1.0);
    }

    private int step() {
        return play.stepOf(apprentice, LEAD);
    }
}
