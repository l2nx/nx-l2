/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.ArenaEventsTest.Coliseum;
import app.l2nx.highfive.scripts.custom.events.FlagInHand;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
class CtFTest {
    private static final int MANAGER = 70_012;
    private static final int HEADQUARTERS_OF_BLUE = 82_016;
    private static final int HEADQUARTERS_OF_RED = 82_017;
    private static final int FLAG_OF_BLUE = 13_531;
    private static final int FLAG_OF_RED = 13_534;
    private static final Duration FIGHT = Duration.ofMinutes(20);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Map<Player, Integer> flags = new HashMap<>();
    private MockedStatic<FlagInHand> flagInHand;
    private Coliseum coliseum;
    private Player blue;
    private Player otherBlue;
    private Player red;
    private Player otherRed;

    @BeforeEach
    void beginTheFight() {
        flagInHand = mockStatic(FlagInHand.class);
        flagInHand.when(() -> FlagInHand.take(any(), anyInt())).thenAnswer(call -> {
            flags.put(call.getArgument(0), call.getArgument(1));
            return true;
        });
        flagInHand
                .when(() -> FlagInHand.isIn(any()))
                .thenAnswer(call -> flags.containsKey(call.<Player>getArgument(0)));
        flagInHand.when(() -> FlagInHand.giveBack(any())).thenAnswer(call -> flags.remove(call.<Player>getArgument(0)));
        coliseum = new Coliseum(CtF::new);
        coliseum.play.start();
        coliseum.begin();
        final List<Player> players = coliseum.signUp(4, MANAGER);
        pass(Duration.ofMinutes(10));
        pass(Duration.ofMinutes(1));
        final List<Player> blues = coliseum.playersOf(Team.BLUE, players);
        final List<Player> reds = coliseum.playersOf(Team.RED, players);
        blue = blues.getFirst();
        otherBlue = blues.getLast();
        red = reds.getFirst();
        otherRed = reds.getLast();
    }

    @AfterEach
    void close() {
        coliseum.close();
        flagInHand.close();
    }

    private void pass(Duration time) {
        coliseum.play.pass(time);
    }

    private static int headquartersOf(Team side) {
        return side == Team.BLUE ? HEADQUARTERS_OF_BLUE : HEADQUARTERS_OF_RED;
    }

    private void click(Player player, Team headquarters, double distance) {
        final Npc npc = coliseum.npcs(headquartersOf(headquarters)).getFirst();
        when(npc.getName()).thenReturn(headquarters == Team.BLUE ? "Blue" : "Red");
        when(player.calculateDistance2D(npc)).thenReturn(distance);
        coliseum.play.firstTalk(player, npc);
        // Every click ends with it.
        coliseum.told(player).remove(ActionCancelled.INSTANCE);
    }

    /** Nobody has read anything since. */
    private void takesTheFlagOfRed(Player player) {
        click(player, Team.RED, 0);
        assertThat(flags).containsEntry(player, FLAG_OF_RED);
        coliseum.forgetWhatWasTold();
    }

    private void assertAtHome(Team flag) {
        assertThat(flags).isEmpty();
        assertThat(coliseum.npcs(headquartersOf(flag))).hasSize(1);
    }

    private static ScreenTextShown line(ScriptText text, int seconds, Player... named) {
        final ScreenTextShown.ScreenTextShownBuilder line =
                ScreenTextShown.builder(text, Duration.ofSeconds(seconds)).fade(true);
        for (Player player : named) {
            line.player(player.getName());
        }
        return line.build();
    }

    private static ScreenTextShown aboutAFlag(ScriptText text, int seconds, Player player, String flag) {
        return ScreenTextShown.builder(text, Duration.ofSeconds(seconds))
                .text(player.getName())
                .text(flag)
                .build();
    }

    private static ScreenTextShown points(int ofBlue, int ofRed) {
        return ScreenTextShown.builder(ScriptText.TEAM_SCORE, Duration.ofSeconds(15))
                .number(ofBlue)
                .number(ofRed)
                .position(Position.BOTTOM_RIGHT)
                .fade(true)
                .build();
    }

    @Test
    void match_shouldBePlayedByTheTable() {
        verify(coliseum.speech)
                .announce(ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                        .text(ScriptText.NAME_OF_CTF)
                        .number(10)
                        .build());
        assertThat(coliseum.lowestLevel()).isEqualTo(76);
        assertThat(coliseum.template()).isEqualTo(3_050);
        assertThat(coliseum.placeOf(blue)).isEqualTo(Coliseum.pointOf(200_143));
        assertThat(coliseum.placeOf(red)).isEqualTo(Coliseum.pointOf(200_144));
        assertThat(coliseum.told(blue))
                .contains(
                        line(ScriptText.CTF_STARTED, 5).toBuilder().effect(true).build());

        coliseum.enter(red, Coliseum.BASE_OF_BLUE);
        assertThat(coliseum.told(red)).endsWith(line(ScriptText.EVENT_ENEMY_HEADQUARTERS, 7));
    }

    @Test
    void headquarters_shouldStandThere_whenTheFightBegins() {
        assertThat(coliseum.npcs(HEADQUARTERS_OF_BLUE))
                .singleElement()
                .extracting(coliseum::placeOf)
                .isEqualTo(new Location(148_487, 46_703, -3_414, 297));
        assertThat(coliseum.npcs(HEADQUARTERS_OF_RED))
                .singleElement()
                .extracting(coliseum::placeOf)
                .isEqualTo(new Location(150_452, 46_714, -3_414, 34_490));
    }

    @ParameterizedTest
    @EnumSource(
            value = Team.class,
            names = {"BLUE", "RED"})
    void clickOnTheHeadquartersOfTheEnemy_shouldTakeTheFlag(Team side) {
        final Player taker = side == Team.BLUE ? blue : red;
        final Team enemy = side == Team.BLUE ? Team.RED : Team.BLUE;
        final String flag = side == Team.BLUE ? "Red" : "Blue";
        coliseum.play.write("flag_enemy.html", "%player% of %team% has the flag of %enemyteam%");
        coliseum.forgetWhatWasTold();

        click(taker, enemy, 70.9);

        assertThat(flags).containsOnly(Map.entry(taker, side == Team.BLUE ? FLAG_OF_RED : FLAG_OF_BLUE));
        assertThat(coliseum.npcs(headquartersOf(enemy))).isEmpty();
        assertThat(coliseum.npcs(headquartersOf(side))).hasSize(1);
        assertThat(coliseum.play.pagesOf(taker))
                .endsWith("%s of %s has the flag of %s"
                        .formatted(taker.getName(), side == Team.BLUE ? "Blue" : "Red", flag));
        for (Player player : List.of(blue, otherBlue, red, otherRed)) {
            assertThat(coliseum.told(player)).containsExactly(aboutAFlag(ScriptText.FLAG_TAKEN, 7, taker, flag));
        }
    }

    @Test
    void clickFromTooFarAway_shouldBeRefused() {
        coliseum.forgetWhatWasTold();

        click(blue, Team.RED, 71);
        assertThat(flags).isEmpty();
        assertThat(coliseum.takeTold(blue)).isEqualTo(tooFarFrom("Red"));
        takesTheFlagOfRed(blue);
        click(blue, Team.BLUE, 71);

        assertThat(flags).containsKey(blue);
        assertThat(coliseum.takeTold(blue)).isEqualTo(tooFarFrom("Blue"));
    }

    private static List<Object> tooFarFrom(String headquarters) {
        return List.of(
                ServerTextShown.builder(ScriptText.NPC_REQUEST_REFUSED)
                        .text(headquarters)
                        .build(),
                ServerTextShown.builder(ScriptText.NPC_TOO_FAR)
                        .text(headquarters)
                        .build());
    }

    @Test
    void handsThatAreNotFree_shouldTakeNoFlag() {
        flagInHand.when(() -> FlagInHand.take(any(), anyInt())).thenReturn(false);
        coliseum.forgetWhatWasTold();

        click(blue, Team.RED, 0);

        assertThat(coliseum.told(blue)).containsExactly(ScriptText.CTF_HANDS_NOT_FREE);
        assertThat(coliseum.npcs(HEADQUARTERS_OF_RED)).hasSize(1);
    }

    @Test
    void carrier_shouldScoreAtTheOwnHeadquarters() {
        takesTheFlagOfRed(blue);
        final Npc own = coliseum.npcs(HEADQUARTERS_OF_BLUE).getFirst();

        click(blue, Team.BLUE, 70);

        assertAtHome(Team.RED);
        assertThat(coliseum.told(blue))
                .containsExactly(
                        SkillAnimationPlayed.of(blue, own, 1_034, 1, 1),
                        aboutAFlag(ScriptText.FLAG_CAPTURED, 5, blue, "Red"),
                        points(1, 0));
        pass(FIGHT);
        coliseum.assertPaid(blue, 100_000);
        coliseum.assertPaid(otherBlue, 100_000);
        coliseum.assertNotPaid(red);
    }

    @Test
    void anybodyElse_shouldBeSentAfterTheFlag_atTheOwnHeadquarters() {
        takesTheFlagOfRed(blue);

        click(otherBlue, Team.BLUE, 500);

        assertThat(coliseum.play.pagesOf(otherBlue)).endsWith("flag_friendly.html");
        assertThat(flags).containsOnlyKeys(blue);
        assertThat(coliseum.told(otherBlue)).isEmpty();
    }

    @Test
    void stranger_shouldSeeNothing_atAHeadquarters() {
        final Player gameMaster = coliseum.player("Stranger");

        click(gameMaster, Team.RED, 0);

        assertThat(flags).isEmpty();
        assertThat(coliseum.play.pagesOf(gameMaster)).isEmpty();
    }

    @ParameterizedTest(name = "by the summon: {0}")
    @ValueSource(booleans = {false, true})
    void baseOfTheEnemy_shouldSendTheFlagHome(boolean bySummon) {
        takesTheFlagOfRed(blue);

        coliseum.enter(bySummon ? coliseum.summonOf(blue) : blue, Coliseum.BASE_OF_RED);

        assertAtHome(Team.RED);
        assertThat(coliseum.told(red)).isEmpty();
        pass(Duration.ofSeconds(1));
        assertThat(coliseum.takeTold(red)).containsExactly(line(ScriptText.CTF_ENEMY_BRINGS_FLAG, 4));
        pass(Duration.ofSeconds(3));
        assertThat(coliseum.takeTold(red)).containsExactly(line(ScriptText.CTF_FLAG_BACK, 3));
        assertThat(coliseum.told(otherBlue)).isEmpty();
    }

    @Test
    void ownBase_shouldLeaveTheFlagInTheHand() {
        takesTheFlagOfRed(blue);

        coliseum.enter(blue, Coliseum.BASE_OF_BLUE);

        assertThat(flags).containsOnlyKeys(blue);
    }

    @Test
    void deathOfTheCarrier_shouldSendTheFlagHome_andNameTheKiller() {
        takesTheFlagOfRed(blue);

        coliseum.die(blue, red);

        assertAtHome(Team.RED);
        assertThat(coliseum.told(otherBlue)).endsWith(line(ScriptText.CTF_CARRIER_KILLED, 7, red, blue));
        assertThat(coliseum.told(otherRed)).endsWith(line(ScriptText.CTF_CARRIER_KILLED, 7, red, blue));
    }

    @ParameterizedTest(name = "by a stranger: {0}")
    @ValueSource(booleans = {false, true})
    void deathOfTheCarrier_shouldTellTheOtherSide_whenNobodyOfTheMatchHasKilledThem(boolean byAStranger) {
        takesTheFlagOfRed(blue);

        coliseum.die(blue, byAStranger ? coliseum.player("Stranger") : null);

        assertAtHome(Team.RED);
        assertThat(coliseum.told(red)).containsExactly(line(ScriptText.CTF_FLAG_BACK, 7));
        assertThat(coliseum.told(otherBlue)).isEmpty();
        pass(Duration.ofSeconds(10));
        assertThat(coliseum.isDead(blue)).isFalse();
    }

    @Test
    void carrierWhoLeavesTheGame_shouldLoseTheFlag() {
        takesTheFlagOfRed(blue);

        coliseum.leaveTheGame(blue);

        assertAtHome(Team.RED);
        assertThat(coliseum.told(red)).containsExactly(line(ScriptText.CTF_CARRIER_LEFT, 7, blue));
    }

    @Test
    void carrierWhoIsIdle_shouldLoseTheFlag_withoutALine() {
        takesTheFlagOfRed(blue);
        coliseum.enter(blue, Coliseum.BASE_OF_BLUE);

        pass(Duration.ofMinutes(2));

        assertAtHome(Team.RED);
        assertThat(coliseum.told(red)).hasSize(1).doesNotContain(line(ScriptText.CTF_CARRIER_LEFT, 7, blue));
    }

    /** A kill decides nothing here. */
    @ParameterizedTest(name = "a blue one has died: {0}")
    @ValueSource(booleans = {true, false})
    void kill_shouldBeReported_toTheSideOfTheKiller(boolean blueDies) {
        final Player dead = blueDies ? blue : red;
        final Player killer = blueDies ? red : blue;
        final ServerLineShown report = ServerLineShown.saying(
                        ChatType.WHISPER, killer.getName(), ScriptText.CTF_KILL_REPORT)
                .player(dead.getName())
                .build();
        coliseum.forgetWhatWasTold();

        coliseum.die(dead, killer);

        for (Player one : blueDies ? List.of(red, otherRed) : List.of(blue, otherBlue)) {
            assertThat(coliseum.told(one)).filteredOn(report::equals).hasSize(1);
        }
        for (Player one : blueDies ? List.of(blue, otherBlue) : List.of(red, otherRed)) {
            assertThat(coliseum.told(one))
                    .filteredOn(ServerLineShown.class::isInstance)
                    .isEmpty();
        }
        pass(FIGHT);
        coliseum.assertNotPaid(killer);
    }

    @ParameterizedTest(name = "a game master ends it: {0}")
    @ValueSource(booleans = {false, true})
    void end_shouldTakeTheFlagsAway(boolean byAGameMaster) {
        takesTheFlagOfRed(blue);

        if (byAGameMaster) {
            coliseum.cancel();
        } else {
            pass(FIGHT);
        }

        assertThat(flags).isEmpty();
        assertThat(coliseum.npcs(HEADQUARTERS_OF_BLUE)).isEmpty();
        assertThat(coliseum.npcs(HEADQUARTERS_OF_RED)).isEmpty();
    }
}
