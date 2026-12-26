/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.scripts.quests.warden.Investigators;
import app.l2nx.highfive.scripts.quests.warden.StubbornResistance;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00727_HopeWithinTheDarknessTest {
    private static final String NAME = "Q00727_HopeWithinTheDarkness";
    private static final int WARDEN = 36403;
    private static final int EPAULETTE = 9912;
    private static final int KNIGHT = 36562;
    private static final int FIRST_BOSS = 25653;
    private static final int LAST_BOSS = 25655;
    private static final int LAST_FOLLOWER = 25658;
    private static final Duration UNTIL_IT_COUNTS = Duration.ofMillis(1_500);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = spy(new Bag());
    private final Speech speech = mock(Speech.class);
    private final Casting casting = mock(Casting.class);
    private final FortContracts contracts = mock(FortContracts.class);
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player fighter;
    private Npc warden;

    @BeforeEach
    void setUp() {
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        when(contracts.hasAny(DungeonStage.RESIDENCE)).thenReturn(true);
        stage = new DungeonStage();
        stage.group("victims", 36562, 36563, 36564, 36565);
        stage.group("bosses_1", FIRST_BOSS);
        stage.group("bosses_2", 25654);
        stage.group("bosses_3", LAST_BOSS, LAST_BOSS);
        stage.group("monsters_first_wave", 25656);
        stage.group("monsters_second_wave", 25657);
        stage.group("monsters_third_wave", 25657, LAST_FOLLOWER);
        final Parties parties = new Parties();
        final Investigators investigators = new Investigators(
                ScriptPlay.timers(),
                stage.spawns(),
                speech,
                mock(NpcAi.class),
                casting,
                mock(Death.class),
                mock(Neighbours.class));
        play = stage.play(new Q00727_HopeWithinTheDarkness(
                new Reflections(),
                new Quests(),
                bag,
                parties,
                speech,
                contracts,
                investigators,
                new StubbornResistance(parties, casting)));
        leader = stage.player("Leona");
        fighter = stage.player("Marcus");
        warden = stage.warden(WARDEN);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"79, CastleWarden-04.html", "80, CastleWarden-01.htm"})
    void warden_shouldOfferTheRescue_fromLevel80(int level, String page) {
        when(leader.getLevel()).thenReturn(level);

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly(page);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {0, 1, 3})
    void stranger_shouldBeSentAway(int step) {
        makeAStranger(leader);
        if (step > 0) {
            play.startQuest(leader, NAME, step);
        }

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly("CastleWarden-03.html");
        verify(bag, never()).reward(any(), anyInt(), anyLong());
    }

    @Test
    void story_shouldLeadFromPageToPage() {
        play.talk(leader, warden);
        for (String page : List.of("CastleWarden-02.htm", "CastleWarden-05.htm", "CastleWarden-14.html")) {
            play.click(leader, warden, page);
        }
        play.talk(leader, warden);

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "CastleWarden-01.htm",
                        "CastleWarden-02.htm",
                        "CastleWarden-05.htm",
                        "CastleWarden-14.html",
                        "CastleWarden-15.htm");
        assertThat(play.stepOf(leader, NAME)).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0}, level {1}")
    @CsvSource({
        "stranger, 80, CastleWarden-08.html",
        "of the clan, 79, CastleWarden-07.html",
        "of the clan, 80, CastleWarden-06.htm"
    })
    void entry_shouldTellOfTheQuest_whoHasNotTakenIt(String who, int level, String page) {
        when(leader.getLevel()).thenReturn(level);
        if (who.equals("stranger")) {
            makeAStranger(leader);
        }

        play.click(leader, warden, "enter");

        assertThat(play.pagesOf(leader)).containsExactly(page);
        nobodyEntered();
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "a castle no fortress is bound to",
                        "CastleWarden-13a.html",
                        (test, _) -> when(test.contracts.hasAny(anyInt())).thenReturn(false)),
                refusal(
                        "nobody but the leader",
                        "CastleWarden-09.html",
                        (test, _) -> when(test.leader.getParty()).thenReturn(null)),
                refusal(
                        "a member of another clan",
                        "CastleWarden-11.html of Marcus",
                        (_, member) -> makeAStranger(member)),
                refusal(
                        "a member far away",
                        "CastleWarden-17.html of Marcus",
                        (_, member) -> when(member.getX()).thenReturn(1_001)));
    }

    private static Arguments refusal(
            String name, String page, BiConsumer<Q00727_HopeWithinTheDarknessTest, Player> given) {
        return Arguments.of(Named.of(name, given), page);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void party_shouldStayOutside_with(BiConsumer<Q00727_HopeWithinTheDarknessTest, Player> given, String page) {
        gather();
        given.accept(this, fighter);

        play.click(leader, warden, "enter");

        assertThat(play.pagesOf(leader)).containsExactly(page);
        nobodyEntered();
    }

    @Test
    void party_shouldStayOutside_withAMemberWhoHasNotTakenTheQuest() {
        play.startQuest(leader, NAME, 1);
        stage.party(leader, fighter);
        play.write("CastleWarden-12.html", "Not %player%");

        play.click(leader, warden, "enter");

        assertThat(play.pagesOf(leader)).containsExactly("Not Marcus");
        nobodyEntered();
    }

    @Test
    void party_shouldEnterAtTheWordOfItsLeaderOnly() {
        gather();
        play.write("CastleWarden-10.html", "Bring %leader%");

        play.click(fighter, warden, "enter");

        assertThat(play.pagesOf(fighter)).containsExactly("Bring Leona");
        nobodyEntered();
    }

    @Test
    void entry_shouldLeadEverybodyOn_andKeepTheRewardOfTheLastRun() {
        gather();
        final Player winner = stage.player("Winner");
        play.startQuest(winner, NAME, 3);
        stage.party(leader, fighter, winner);
        play.write("CastleWarden-13.html", "For %clan%");

        play.click(leader, warden, "enter");

        assertThat(play.pagesOf(leader)).containsExactly("For Knights");
        assertThat(stage.templatesOfTheRuns()).containsExactly(80);
        assertThat(List.of(leader.getInstanceId(), fighter.getInstanceId(), winner.getInstanceId()))
                .containsOnly(run());
        assertThat(steps()).containsExactly(2, 2);
        assertThat(play.stepOf(winner, NAME)).isEqualTo(3);
    }

    @ParameterizedTest(name = "warden {0}")
    @CsvSource({"36403, 80", "36404, 81", "36407, 84", "36411, 88"})
    void eachWarden_shouldLeadIntoTheDungeonOfItsCastle(int wardenId, int template) {
        gather();

        play.click(leader, stage.warden(wardenId), "enter");

        assertThat(stage.templatesOfTheRuns()).containsExactly(template);
    }

    @Test
    void dungeon_shouldBeClosedForFourHours_butOpenToThoseOfTheRun() {
        enter();
        stage.put(fighter, 0);
        play.click(fighter, warden, "enter");
        assertThat(fighter.getInstanceId()).isEqualTo(run());

        stage.close(stage.dungeon());
        stage.pass(Duration.ofHours(4).minusSeconds(1));
        play.click(leader, warden, "enter");
        assertThat(play.pagesOf(leader)).endsWith("CastleWarden-18.html");
        assertThat(stage.templatesOfTheRuns()).hasSize(1);

        stage.pass(Duration.ofSeconds(1));
        play.click(leader, warden, "enter");
        assertThat(stage.templatesOfTheRuns()).hasSize(2);
        assertThat(steps()).as("a lost run is repeated").containsExactly(2, 2);
    }

    @Test
    void waves_shouldCome_firstTheirBossesAndThenThoseWhoFollow() {
        enter();
        stage.pass(Duration.ofSeconds(119));
        assertThat(stage.idsOfAll()).isEmpty();

        stage.pass(Duration.ofSeconds(1));
        assertThat(stage.idsOfAll()).containsExactly(36562, 36563, 36564, 36565, FIRST_BOSS);
        final String[] groups = {
            "bosses_1", "monsters_first_wave", "bosses_2", "monsters_second_wave", "bosses_3", "monsters_third_wave"
        };
        final int[] minutesBefore = {0, 3, 5, 3, 5, 3};
        for (int i = 1; i < groups.length; i++) {
            stage.pass(Duration.ofMinutes(minutesBefore[i]).minusSeconds(1));
            assertThat(waves()).hasSize(i);
            stage.pass(Duration.ofSeconds(1));
            assertThat(waves()).hasSize(i + 1).endsWith(groups[i]);
        }
        stage.pass(Duration.ofMinutes(8));
        assertThat(waves()).containsExactly(groups);
    }

    @Test
    void waves_shouldCome_whileNobodyIsInside() {
        enter();
        stage.put(leader, 0);
        stage.put(fighter, 0);

        comeToTheLastWave();

        assertThat(waves()).hasSize(6);
    }

    @ParameterizedTest(name = "boss {0}")
    @CsvSource({
        "25653, I_LL_RIP_THE_FLESH_FROM_YOUR_BONES",
        "25654, YOU_LL_FLOUNDER_IN_DELUSION_FOR_THE_REST_OF_YOUR_LIFE",
        "25655, THERE_IS_NO_ESCAPE_FROM_THIS_PLACE"
    })
    void boss_shouldSpeak_whenItComesAndWhenItDies(int bossId, NpcStringId threat) {
        enter();
        final Attackable boss = stage.bring(bossId, run());

        stage.pass(Duration.ZERO);
        verify(speech).say(boss, threat);
        stage.dieUntold(boss);

        verify(speech).say(boss, NpcStringId.HOW_DARE_YOU);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {25653, 25654, 25655, 25656, 25657, 25658})
    void invader_shouldTakeTheBlessings_ofWhoIsFarAboveIt(int invaderId) {
        enter();
        final Attackable invader = stage.bring(invaderId, run());
        when(invader.getLevel()).thenReturn(71);
        when(leader.getDanceCount()).thenReturn(1);

        play.attack(leader, invader, false);

        verify(casting).castBeside(eq(invader), eq(leader), any());
    }

    @Test
    void rescue_shouldBeWon_whenAllInvadersAreDead_alsoByTheBlowOfAnInvestigator() {
        enter();
        comeToTheLastWave();
        final List<Attackable> invaders = invaders();
        assertThat(invaders).hasSize(8);

        invaders.subList(0, 7).forEach(stage::dieUntold);
        stage.pass(UNTIL_IT_COUNTS);
        assertThat(steps()).as("one is alive").containsExactly(2, 2);
        verify(stage.dungeon(), never()).setDuration(anyInt());

        stage.dieUntold(invaders.getLast());
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(3, 3);
        verify(stage.dungeon()).setDuration(300_000);
        verify(stage.dungeon()).setEmptyDestroyTime(0);
    }

    @Test
    void rescue_shouldNotBeWon_beforeTheLastWave() {
        enter();
        stage.pass(Duration.ofMinutes(2));
        stage.pass(Duration.ofMinutes(3));

        invaders().forEach(stage::dieUntold);
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(2, 2);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"outside", "not let in"})
    void victory_shouldNotCount_forWhoIs(String what) {
        enter();
        comeToTheLastWave();
        Player member = fighter;
        if (what.equals("outside")) {
            stage.put(fighter, 0);
        } else {
            member = stage.player("Latecomer");
            play.startQuest(member, NAME, 2);
            stage.put(member, run());
        }

        win();

        assertThat(play.stepOf(leader, NAME)).isEqualTo(3);
        assertThat(play.stepOf(member, NAME)).isEqualTo(2);
    }

    @Test
    void victory_shouldCount_whenItsKillerLeavesTheGameAtOnce() {
        enter();
        comeToTheLastWave();

        invaders().forEach(invader -> stage.kill(leader, invader));
        stage.logOut(leader);
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(play.stepOf(fighter, NAME)).isEqualTo(3);
    }

    @Test
    void rescue_shouldBeLost_withTheFirstInvestigatorWhoDies() {
        enter();
        stage.pass(Duration.ofMinutes(2));

        stage.kill(null, stage.last(KNIGHT));
        stage.pass(UNTIL_IT_COUNTS);
        verify(stage.dungeon()).setDuration(300_000);
        verify(stage.dungeon()).setEmptyDestroyTime(0);
        stage.pass(Duration.ofMinutes(3));
        stage.pass(Duration.ofMinutes(8));

        assertThat(waves()).containsExactly("bosses_1");
        assertThat(steps()).containsExactly(2, 2);
    }

    @Test
    void investigators_shouldTellHowTheRescueGoes() {
        enter();
        stage.pass(Duration.ofMinutes(2));
        final Attackable knight = stage.last(KNIGHT);

        play.firstTalk(leader, knight);
        stage.pass(Duration.ofMinutes(3));
        play.firstTalk(leader, knight);
        passTheOtherWaves();
        play.firstTalk(leader, knight);
        win();
        play.firstTalk(leader, knight);

        assertThat(play.pagesOf(leader))
                .endsWith("Victim-01.html", "Victim-02.html", "Victim-02.html", "Victim-03.html");
    }

    @Test
    void investigator_shouldLeadOutForGood_toWhereTheLeaderStood() {
        when(leader.getX()).thenReturn(5);
        enter();
        stage.pass(Duration.ofMinutes(2));

        play.talk(fighter, stage.last(KNIGHT));

        verify(fighter).teleToLocation(new Location(5, 0, 0), 0, 0);
        play.click(fighter, warden, "enter");
        assertThat(fighter.getInstanceId()).as("no way back").isZero();
    }

    @Test
    void reward_shouldBePaidOnce() {
        play.startQuest(leader, NAME, 3);

        play.talk(leader, warden);
        play.talk(leader, warden);

        verify(bag).reward(leader, EPAULETTE, 159);
        assertThat(play.pagesOf(leader)).containsExactly("CastleWarden-16.html", "CastleWarden-01.htm");
    }

    @Test
    void warden_shouldShowTheWayBack_toWhoHasLostTheRun() {
        play.startQuest(leader, NAME, 2);

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly("CastleWarden-15.htm");
        verify(bag, never()).reward(any(), anyInt(), anyLong());
    }

    private void gather() {
        play.startQuest(leader, NAME, 1);
        play.startQuest(fighter, NAME, 1);
        for (String page : List.of("CastleWarden-11.html", "CastleWarden-17.html")) {
            play.write(page, page + " of %player%");
        }
        stage.party(leader, fighter);
    }

    private void enter() {
        gather();
        play.click(leader, warden, "enter");
    }

    private void comeToTheLastWave() {
        stage.pass(Duration.ofMinutes(2));
        stage.pass(Duration.ofMinutes(3));
        passTheOtherWaves();
    }

    private void passTheOtherWaves() {
        for (int minutes : new int[] {5, 3, 5, 3}) {
            stage.pass(Duration.ofMinutes(minutes));
        }
    }

    private void win() {
        invaders().forEach(invader -> stage.kill(leader, invader));
        stage.pass(UNTIL_IT_COUNTS);
    }

    private List<Attackable> invaders() {
        return stage.npcs(FIRST_BOSS, 25654, LAST_BOSS, 25656, 25657, LAST_FOLLOWER)
                .toList();
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private List<Integer> steps() {
        return List.of(play.stepOf(leader, NAME), play.stepOf(fighter, NAME));
    }

    private static void makeAStranger(Player player) {
        final Clan strangers = mock(Clan.class);
        when(strangers.getCastleId()).thenReturn(DungeonStage.RESIDENCE + 1);
        when(player.getClan()).thenReturn(strangers);
    }

    private void nobodyEntered() {
        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }

    private List<String> waves() {
        return stage.calledGroups().stream()
                .filter(group -> !group.equals("victims"))
                .toList();
    }
}
