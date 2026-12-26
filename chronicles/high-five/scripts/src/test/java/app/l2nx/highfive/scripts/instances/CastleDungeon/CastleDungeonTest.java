/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CastleDungeon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionSettings;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.siege.FortContracts.Answer;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.random.RandomGenerator;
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
class CastleDungeonTest {
    private static final int WARDEN_OF_GLUDIO = 36_403;
    private static final int GLUDIO = 1;
    private static final int PRISON_OF_GLUDIO = 13;

    private static final Location LEFT = new Location(12188, -48770, -3008);
    private static final Location MIDDLE = new Location(12218, -48770, -3008);
    private static final Location RIGHT = new Location(12248, -48770, -3008);
    private static final Location PLACE_OF_THE_BOSSES = new Location(11793, -49190, -3008, 0);

    private final Dice dice = new Dice();
    private final FortContracts contracts = mock(FortContracts.class);
    private final Siege siege = mock(Siege.class);
    private FixedClockBinding clock;
    private ChangedSetting<ReflectionSettings> settings;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player fighter;
    private Player healer;
    private Npc warden;

    private static final class Dice implements RandomGenerator {
        private final Queue<Integer> draws = new ArrayDeque<>();

        private void lay(Integer... numbers) {
            draws.addAll(List.of(numbers));
        }

        @Override
        public long nextLong() {
            throw new AssertionError("a draw the test does not know");
        }

        @Override
        public int nextInt(int bound) {
            final int draw = draws.isEmpty() ? 0 : draws.remove();
            assertThat(draw).isLessThan(bound);
            return draw;
        }
    }

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        settings = ChangedSetting.of(GameSettings.REFLECTION, "closes-after=7m");
        when(contracts.answerOf(anyInt())).thenReturn(Answer.SIGNED);
        stage = new DungeonStage();
        play = stage.play(new CastleDungeon(new Reflections(), new Parties(), contracts, stage.spawns()));
        leader = stage.player("Leona");
        fighter = stage.player("Marcus");
        healer = stage.player("Selina");
        warden = wardenOf(WARDEN_OF_GLUDIO, GLUDIO);
    }

    @AfterEach
    void tearDown() {
        stage.close();
        settings.close();
        clock.close();
    }

    private Npc wardenOf(int wardenId, int castleId) {
        final Clan clan = leader.getClan();
        when(clan.getCastleId()).thenReturn(castleId);
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(castleId);
        when(castle.getSiege()).thenReturn(siege);
        final Npc ofTheCastle = stage.warden(wardenId);
        when(ofTheCastle.getCastle()).thenReturn(castle);
        return ofTheCastle;
    }

    private void enter() {
        stage.party(leader, fighter);
        play.talk(leader, warden);
        assertThat(leader.getInstanceId()).isEqualTo(run());
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private static void makeAStranger(Player player) {
        final Clan other = mock(Clan.class);
        when(player.getClan()).thenReturn(other);
    }

    private static void lockUntil(Player player, long until) {
        WorldLoopExtension.runInPass(() -> Reentries.lock(player, PRISON_OF_GLUDIO, until));
    }

    @Test
    void warden_shouldShowItsPage_onTheFirstClick() {
        play.firstTalk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly("36403.html");
    }

    @ParameterizedTest(name = "warden {0}")
    @CsvSource({
        "36403, 1, 13, 101 102",
        "36404, 2, 14, 103",
        "36405, 3, 15, 104",
        "36406, 4, 16, 105",
        "36407, 5, 17, 106 107",
        "36408, 6, 18, 108",
        "36409, 7, 19, 109",
        "36410, 8, 20, 110",
        "36411, 9, 21, 111"
    })
    void prison_shouldOpen_onceTheFortressesOfItsCastleHaveAnswered(
            int wardenId, int castleId, int template, String fortresses) {
        warden = wardenOf(wardenId, castleId);
        stage.party(leader, fighter);
        when(contracts.answerOf(anyInt())).thenReturn(Answer.NONE);

        final int[] itsOwn =
                Arrays.stream(fortresses.split(" ")).mapToInt(Integer::parseInt).toArray();
        for (int fortress : itsOwn) {
            play.talk(leader, warden);
            assertThat(play.pagesOf(leader)).last().isEqualTo("36403-05.html");
            assertThat(stage.templatesOfTheRuns()).isEmpty();
            when(contracts.answerOf(fortress)).thenReturn(Answer.REFUSED);
        }
        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).hasSize(itsOwn.length);
        assertThat(stage.templatesOfTheRuns()).containsExactly(template);
    }

    @Test
    void party_shouldReadOneReasonAfterTheOther() {
        play.talk(leader, warden);
        assertThat(play.pagesOf(leader)).containsExactly("36403-01.html");

        final Clan clan = leader.getClan();
        stage.party(leader, fighter);
        when(siege.isInProgress()).thenReturn(true);
        when(contracts.answerOf(anyInt())).thenReturn(Answer.NONE);
        makeAStranger(fighter);
        lockUntil(leader, WorldLoopExtension.WALL_START.toEpochMilli() + 1);
        when(fighter.getX()).thenReturn(2_000);

        play.talk(fighter, warden);
        verify(fighter).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        assertThat(play.pagesOf(fighter)).isEmpty();

        play.talk(leader, warden);
        when(siege.isInProgress()).thenReturn(false);
        play.talk(leader, warden);
        when(contracts.answerOf(anyInt())).thenReturn(Answer.SIGNED);
        play.talk(leader, warden);
        when(fighter.getClan()).thenReturn(clan);
        play.talk(leader, warden);
        assertThat(play.pagesOf(leader))
                .containsExactly("36403-01.html", "36403-04.html", "36403-05.html", "36403-02.html", "36403-03.html");

        lockUntil(leader, WorldLoopExtension.WALL_START.toEpochMilli());
        play.talk(leader, warden);
        verify(leader)
                .tell(MessageShown.builder(
                                MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED)
                        .player("Marcus")
                        .build());
        assertThat(stage.templatesOfTheRuns()).isEmpty();

        when(fighter.getX()).thenReturn(0);
        play.talk(leader, warden);
        assertThat(stage.templatesOfTheRuns()).containsExactly(PRISON_OF_GLUDIO);
    }

    @ParameterizedTest(name = "the lord: {0}")
    @CsvSource({"true, 36403-05.html", "false, 36403-02.html"})
    void leaderOfAnotherClan_shouldHearOfTheFortress_onlyAsTheLord(boolean lord, String page) {
        stage.party(leader, fighter);
        makeAStranger(leader);
        when(warden.isMyLord(leader)).thenReturn(lord);
        when(contracts.answerOf(anyInt())).thenReturn(Answer.NONE);

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly(page);
    }

    @Test
    void member_shouldBeRefused_withoutAClan() {
        stage.party(leader, fighter);
        when(fighter.getClan()).thenReturn(null);

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly("36403-02.html");
    }

    @Test
    void eachMember_shouldArriveAtAnEntranceOfTheirOwn() {
        stage.party(leader, fighter, healer);
        dice.lay(0, 1, 2);

        play.talk(leader, warden);

        verify(leader).teleToLocation(LEFT, run(), 0);
        verify(fighter).teleToLocation(MIDDLE, run(), 0);
        verify(healer).teleToLocation(RIGHT, run(), 0);
    }

    @Test
    void whoHasARun_shouldGoBackIntoIt_whateverHasChanged() {
        enter();
        stage.put(fighter, 0);
        when(siege.isInProgress()).thenReturn(true);
        when(fighter.getParty()).thenReturn(null);
        dice.lay(2);

        play.talk(fighter, warden);

        verify(fighter).teleToLocation(RIGHT, run(), 0);
        assertThat(play.pagesOf(fighter)).isEmpty();
        assertThat(stage.templatesOfTheRuns()).hasSize(1);
        assertThat(stage.idsOfAll()).as("bosses").hasSize(1);
    }

    @ParameterizedTest(name = "draws {0}, {1}, {2}")
    @CsvSource({
        "0, 0, 0, 25546, 25553, 25563",
        "1, 1, 1, 25549, 25554, 25566",
        "2, 2, 2, 25552, 25557, 25569",
        "0, 3, 0, 25546, 25560, 25563"
    })
    void bosses_shouldComeOneAfterTheOther_andTheThirdEndTheRun(
            int firstDraw, int secondDraw, int thirdDraw, int first, int second, int third) {
        dice.lay(0, 0, firstDraw, secondDraw, thirdDraw);
        enter();
        final Instance prison = stage.dungeon();

        assertThat(stage.idsOfAll()).containsExactly(first);
        stage.kill(fighter, stage.last(first));
        assertThat(stage.idsOfAll()).containsExactly(first, second);
        stage.kill(fighter, stage.last(second));
        assertThat(stage.idsOfAll()).containsExactly(first, second, third);
        for (int boss : new int[] {first, second, third}) {
            verify(stage.spawns()).spawn(boss, PLACE_OF_THE_BOSSES, run());
        }
        verify(prison, never()).setDuration(anyInt());

        stage.kill(fighter, stage.last(third));

        verify(prison).setDuration(7 * 60_000);
        verify(prison).setEmptyDestroyTime(0);
        assertThat(stage.idsOfAll()).hasSize(3);
    }

    @Test
    void boss_shouldBringNoOther_whenNoPlayerHasKilledIt() {
        enter();

        stage.dieUntold(stage.last(25546));

        assertThat(stage.idsOfAll()).containsExactly(25546);
    }

    @ParameterizedTest(name = "boss {0}")
    @ValueSource(ints = {25546, 25553, 25563})
    void boss_shouldChangeNothingInThePrison_whenItDiesElsewhere(int bossId) {
        enter();
        final Attackable elsewhere = stage.bring(bossId, 0);

        stage.kill(leader, elsewhere);

        verify(stage.spawns()).spawn(anyInt(), any(), anyInt());
        verify(stage.dungeon(), never()).setDuration(anyInt());
    }
}
