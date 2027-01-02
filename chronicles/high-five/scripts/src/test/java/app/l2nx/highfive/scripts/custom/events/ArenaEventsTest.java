/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.combat.PendingRevivals;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.PeaceZone;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.StartableEvent;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown.Score;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.combat.CreatureDied;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

/** The course of the arena with games of the test. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
public class ArenaEventsTest {
    private static final int MANAGER = 70_001;
    private static final Duration SECOND = Duration.ofSeconds(1);
    private static final Duration MINUTE = Duration.ofMinutes(1);
    private static final Location IN_GIRAN = new Location(83_425, 148_585, -3_406, 32_938);
    private static final Location PLACE = new Location(10, 20, 30);

    private static final ArenaRules ALONE = ArenaRules.builder()
            .manager(MANAGER)
            .reflection(3_049)
            .name(ScriptText.NAME_OF_DEATHMATCH)
            .beginning(ScriptText.EVENT_FIGHT_BEGINS)
            .signUp(MINUTE)
            .gathering(Duration.ofSeconds(20))
            .fight(Duration.ofMinutes(3))
            .lowestLevel(85)
            .prize(1_000)
            .places(Map.of(Team.NONE, () -> PLACE))
            .build();
    private static final ArenaRules LONG = ALONE.toBuilder()
            .name(ScriptText.NAME_OF_TVT)
            .signUp(Duration.ofMinutes(10))
            .gathering(MINUTE)
            .fight(Duration.ofMinutes(20))
            .build();

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final List<String> heard = new ArrayList<>();
    private Coliseum coliseum;

    /** Remembers what it was told. */
    private final class Game implements ArenaGame {
        @Override
        public void begun(ArenaMatch match) {
            heard.add("begun");
        }

        @Override
        public void died(ArenaMatch match, Player dead, Player killer) {
            heard.add("died " + dead.getName() + " by " + (killer == null ? null : killer.getName()));
        }

        @Override
        public void leaving(ArenaMatch match, Player player, boolean idle) {
            assertThat(match.players()).contains(player);
            heard.add("leaving " + player.getName() + (idle ? " idle" : ""));
        }

        @Override
        public void over(ArenaMatch match) {
            heard.add("over");
        }
    }

    /** Each of them a game of its own, with a manager of its own. */
    private final class Games implements Script {
        private final ArenaEvents arena;
        private final List<ArenaRules> rules;

        private Games(ArenaEvents arena, ArenaRules... rules) {
            this.arena = arena;
            this.rules = List.of(rules);
        }

        @Override
        public void register(ScriptRegistration on) {
            for (ArenaRules one : rules) {
                arena.define(on, one, new Game());
            }
        }
    }

    @AfterEach
    void close() {
        coliseum.close();
    }

    private void open(ArenaRules... rules) {
        coliseum = new Coliseum(arena -> new Games(arena, rules));
    }

    private void pass(Duration time) {
        coliseum.play.pass(time);
    }

    /** The sign-up is over, and everybody stands in the arena. */
    private List<Player> enterTheArena(ArenaRules rules, int count) {
        open(rules);
        coliseum.begin();
        final List<Player> players = coliseum.signUp(count, MANAGER);
        pass(rules.signUp());
        return players;
    }

    private List<Player> fight(ArenaRules rules, int count) {
        final List<Player> players = enterTheArena(rules, count);
        pass(rules.gathering());
        coliseum.forgetWhatWasTold();
        return players;
    }

    private List<ServerLineShown> lines() {
        final ArgumentCaptor<ServerLineShown> lines = ArgumentCaptor.forClass(ServerLineShown.class);
        verify(coliseum.speech, atLeast(0)).announce(lines.capture());
        return lines.getAllValues();
    }

    private static ServerLineShown call(ArenaRules rules, int minutes) {
        return ServerLineShown.announcing(ScriptText.EVENT_REGISTRATION_OPEN)
                .text(rules.name())
                .number(minutes)
                .build();
    }

    private static ServerLineShown line(ScriptText text, ArenaRules rules) {
        return ServerLineShown.announcing(text).text(rules.name()).build();
    }

    private static ScreenTextShown withEffect(ScriptText key, int seconds) {
        return Coliseum.onScreen(key, seconds).toBuilder().effect(true).build();
    }

    private static MatchScoresShown scores(MatchPhase phase, Object... namesAndKills) {
        final List<Score> scores = new ArrayList<>();
        for (int i = 0; i < namesAndKills.length; i += 2) {
            scores.add(new Score((String) namesAndKills[i], (int) namesAndKills[i + 1]));
        }
        return new MatchScoresShown(phase, scores);
    }

    private static ScreenLineShown number(int number) {
        return ScreenLineShown.of(String.valueOf(number), Duration.ofSeconds(4)).fading();
    }

    @Nested
    class TheSignUp {
        @Test
        void begin_shouldCallForPlayers_againInTheLastFiveMinutes() {
            open(LONG);
            coliseum.begin();
            assertThat(lines()).containsExactly(call(LONG, 10), line(ScriptText.EVENT_REGISTER_IN_GIRAN, LONG));

            pass(MINUTE.multipliedBy(5).minusMillis(1));
            assertThat(lines()).hasSize(2);
            pass(Duration.ofMillis(1));
            for (int minutes = 5; minutes > 0; minutes--) {
                assertThat(lines()).hasSize(8 - minutes).endsWith(call(LONG, minutes));
                pass(MINUTE);
            }
        }

        @Test
        void begin_shouldCallOnce_forASignUpOfAMinute() {
            open(ALONE);
            coliseum.begin();

            pass(MINUTE.minusMillis(1));

            assertThat(lines()).containsExactly(call(ALONE, 1), line(ScriptText.EVENT_REGISTER_IN_GIRAN, ALONE));
        }

        @Test
        void manager_shouldStandInGiran_forTheTimeOfTheSignUp() {
            open(LONG);
            coliseum.begin();
            final Npc manager = coliseum.npcs(MANAGER).getFirst();
            assertThat(coliseum.placeOf(manager)).isEqualTo(IN_GIRAN);

            pass(LONG.signUp());

            assertThat(coliseum.npcs(MANAGER)).isEmpty();
        }

        @Test
        void manager_shouldTellHowManyHaveSignedUp() {
            open(ALONE);
            coliseum.begin();
            coliseum.play.write("manager-register.html", "come, %player_numbers%");
            coliseum.play.write("manager-cancel.html", "go, %player_numbers%");
            final Player first = coliseum.player("First");
            final Player second = coliseum.player("Second");
            final Npc manager = coliseum.npcs(MANAGER).getFirst();

            coliseum.play.firstTalk(first, manager);
            coliseum.signUp(first, MANAGER);
            coliseum.play.firstTalk(first, manager);
            coliseum.play.firstTalk(second, manager);

            assertThat(coliseum.play.pagesOf(first)).containsExactly("come, 0", "registration-success.html", "go, 1");
            assertThat(coliseum.play.pagesOf(second)).containsExactly("come, 1");
        }

        @Test
        void participate_shouldAskWhoMay() {
            open(ALONE);
            coliseum.begin();
            final Player player = coliseum.player("Player");

            coliseum.signUp(player, MANAGER);
            assertThat(coliseum.isRegistered(player)).isTrue();
            assertThat(coliseum.lowestLevel).isEqualTo(85);
            coliseum.signUp(player, MANAGER);

            assertThat(coliseum.play.pagesOf(player))
                    .containsExactly("registration-success.html", "registration-failed.html");
        }

        @Test
        void cancel_shouldTakeThePlayerOffTheList() {
            open(ALONE);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);

            leaveTheList(players.getFirst());
            assertThat(coliseum.isRegistered(players.getFirst())).isFalse();
            assertThat(coliseum.play.pagesOf(players.getFirst())).endsWith("registration-canceled.html");
            pass(MINUTE);

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, ALONE));
        }

        /** The page stays open in the client. */
        @Test
        void cancel_shouldKeepThePlaceInAnotherEvent() {
            open(ALONE);
            coliseum.begin();
            final Player player = coliseum.player("Player");
            WorldLoopExtension.runInPass(() -> EventPlayers.register(player));

            leaveTheList(player);

            assertThat(coliseum.isRegistered(player)).isTrue();
            assertThat(coliseum.play.pagesOf(player)).isEmpty();
        }

        private void leaveTheList(Player player) {
            coliseum.play.click(player, coliseum.npcs(MANAGER).getFirst(), "CancelParticipation");
        }

        @Test
        void match_shouldBeCalledOff_withThree() {
            open(LONG);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(3, MANAGER);

            pass(LONG.signUp());

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, LONG));
            assertThat(players).noneMatch(coliseum::isRegistered);
            assertThat(coliseum.isRunning()).isFalse();
        }

        @ParameterizedTest(name = "connection: {0}")
        @ValueSource(ints = {0, 2})
        void match_shouldNotCountWhoHasLostTheConnection(int state) {
            open(LONG);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);
            when(players.getFirst().isOnlineInt()).thenReturn(state);

            pass(LONG.signUp());

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, LONG));
            assertThat(coliseum.isRegistered(players.getFirst())).isFalse();
        }

        @Test
        void match_shouldNotCountWhoHasLeftTheGame() {
            open(LONG);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);

            coliseum.leaveTheGame(players.getFirst());
            pass(LONG.signUp());

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, LONG));
            assertThat(heard).isEmpty();
        }

        @Test
        void deathOnTheList_shouldBeLikeAnyOther() {
            open(LONG);
            coliseum.begin();
            final Player player = coliseum.signUp(1, MANAGER).getFirst();

            coliseum.die(player, null);
            pass(Duration.ofSeconds(11));

            assertThat(coliseum.isDead(player)).isTrue();
            assertThat(heard).isEmpty();
        }
    }

    @Nested
    class OneForEachAddress {
        private final ChangedSetting<PlayersPerAddressSettings> perAddress = ChangedSetting.of(
                GameSettings.PLAYERS_PER_ADDRESS, new PlayersPerAddressSettings(0, 0, 1, 0, 0, false, List.of()));
        private final AntiFeedManager addresses = mock(AntiFeedManager.class);
        private Player player;

        private void begin() {
            open(ALONE);
            coliseum.bind(mockStatic(AntiFeedManager.class))
                    .when(AntiFeedManager::getInstance)
                    .thenReturn(addresses);
            coliseum.bind(perAddress);
            coliseum.begin();
            player = coliseum.player("Player");
        }

        @ParameterizedTest(name = "a place is left: {0}")
        @ValueSource(booleans = {true, false})
        void participate_shouldTakeAPlaceOfTheAddress(boolean left) {
            begin();
            final InOrder order = inOrder(addresses);
            order.verify(addresses).registerEvent(AntiFeedManager.L2EVENT_ID);
            order.verify(addresses).clear(AntiFeedManager.L2EVENT_ID);
            when(addresses.tryAddPlayer(AntiFeedManager.L2EVENT_ID, player, 1)).thenReturn(left);

            coliseum.signUp(player, MANAGER);

            assertThat(coliseum.play.pagesOf(player))
                    .containsExactly(left ? "registration-success.html" : "registration-ip.html");
            assertThat(coliseum.isRegistered(player)).isEqualTo(left);
        }

        @Test
        void cancel_shouldFreeThePlace_onlyOfWhoIsOnTheList() {
            begin();
            when(addresses.tryAddPlayer(anyInt(), any(), anyInt())).thenReturn(true);
            final Npc manager = coliseum.npcs(MANAGER).getFirst();

            coliseum.play.click(player, manager, "CancelParticipation");
            verify(addresses, never()).removePlayer(anyInt(), any());
            coliseum.signUp(player, MANAGER);
            coliseum.play.click(player, manager, "CancelParticipation");

            verify(addresses).removePlayer(AntiFeedManager.L2EVENT_ID, player);
        }
    }

    @Nested
    class TheWait {
        @Test
        void arrival_shouldBringEverybodyToTheirPlace_heldAndProtectedWithTheirSummon() {
            open(ALONE);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);
            final Summon summon = coliseum.summonOf(players.getFirst());

            pass(MINUTE);

            final List<Playable> held = new ArrayList<>(players);
            held.add(summon);
            assertThat(players).allSatisfy(player -> {
                assertThat(coliseum.placeOf(player)).isEqualTo(PLACE);
                assertThat(coliseum.isOn(player)).isTrue();
                assertThat(coliseum.isSolo(player)).isTrue();
                assertThat(coliseum.sideOf(player)).isEqualTo(Team.NONE);
                verify(player).leaveParty();
            });
            held.forEach(one -> {
                verify(coliseum.movements).hold(one);
                verify(coliseum.death).protect(one);
            });
            assertThat(coliseum.npcs(MANAGER)).isEmpty();
            pass(ALONE.gathering().minusMillis(1));
            verify(coliseum.movements, never()).release(any());
            pass(Duration.ofMillis(1));
            held.forEach(one -> {
                verify(coliseum.movements).release(one);
                verify(coliseum.death).unprotect(one);
            });
        }

        @Test
        void screen_shouldShowTheBoard_andTheLastFiveSeconds() {
            final List<Player> players = enterTheArena(LONG, 4);
            final Player one = players.getFirst();
            assertThat(coliseum.takeTold(one))
                    .containsExactly(scores(MatchPhase.BEGINS, "P1", 0, "P2", 0, "P3", 0, "P4", 0));

            pass(LONG.gathering().minusSeconds(6));
            assertThat(coliseum.takeTold(one)).isEmpty();
            for (int left = 5; left > 0; left--) {
                pass(SECOND);
                assertThat(coliseum.takeTold(one)).containsExactly(number(left));
            }
            pass(SECOND);

            assertThat(coliseum.takeTold(one)).containsExactly(withEffect(ScriptText.EVENT_FIGHT_BEGINS, 5));
            assertThat(heard).containsExactly("begun");
        }
    }

    private enum By {
        NOBODY,
        A_STRANGER,
        ANOTHER_PLAYER,
        THEIR_SUMMON
    }

    @Nested
    class ADeath {
        @ParameterizedTest
        @EnumSource(By.class)
        void death_shouldCountForTheKiller_andTheDeadShouldAlwaysGetUp(By by) {
            final List<Player> players = fight(ALONE, 4);
            final Player dead = players.getFirst();
            final Player enemy = players.getLast();
            final Creature killer = switch (by) {
                case NOBODY -> null;
                case A_STRANGER -> coliseum.player("Stranger");
                case ANOTHER_PLAYER -> enemy;
                case THEIR_SUMMON -> coliseum.summonOf(enemy);
            };

            coliseum.die(dead, killer);

            final boolean counts = (by == By.ANOTHER_PLAYER) || (by == By.THEIR_SUMMON);
            final List<Object> shown =
                    counts ? List.of(scores(MatchPhase.GOES_ON, "P4", 1, "P1", 0, "P2", 0, "P3", 0)) : List.of();
            assertThat(coliseum.told(players.get(1))).isEqualTo(shown);
            pass(Duration.ofSeconds(10).minusMillis(1));
            assertThat(coliseum.isDead(dead)).isTrue();
            pass(Duration.ofMillis(1));
            assertThat(coliseum.isDead(dead)).isFalse();
            assertThat(coliseum.placeOf(dead)).isEqualTo(PLACE);
        }

        @Test
        void death_shouldTellTheGameTheKiller_onlyOfThisMatch() {
            final List<Player> players = fight(ALONE, 4);
            heard.clear();

            coliseum.die(players.get(0), players.get(1));
            coliseum.die(players.get(1), coliseum.player("Stranger"));
            coliseum.die(players.get(2), null);

            assertThat(heard).containsExactly("died P1 by P2", "died P2 by null", "died P3 by null");
        }

        /** And who dies again within the ten seconds gets up with the first ones. */
        @Test
        void dead_shouldGetUpAtOnce_byAWayBackOfTheirOwn() {
            final Player dead = fight(ALONE, 4).getFirst();
            coliseum.die(dead, null);
            pass(Duration.ofSeconds(4));

            assertThat(coliseum.clicksAWayBack(dead)).isTrue();
            assertThat(coliseum.isDead(dead)).isFalse();
            pass(SECOND);
            coliseum.die(dead, null);
            pass(Duration.ofSeconds(5));
            assertThat(coliseum.isDead(dead)).isFalse();

            clearInvocations(coliseum.movements);
            pass(Duration.ofSeconds(5));
            verifyNoInteractions(coliseum.movements);
        }

        @Test
        void whoHasDiedBeforeTheSignUpWasOver_shouldGetUpByAWayBack() {
            open(LONG);
            coliseum.begin();
            final Player dead = coliseum.signUp(4, MANAGER).getFirst();
            coliseum.die(dead, null);
            pass(LONG.signUp());
            assertThat(coliseum.isDead(dead)).isTrue();

            coliseum.clicksAWayBack(dead);

            assertThat(coliseum.isDead(dead)).isFalse();
        }
    }

    @Nested
    class WhoIsIdle {
        private Player idle;
        private Player other;

        private void assertWarnedAndPutOut(Duration warning, Duration end) {
            coliseum.forgetWhatWasTold();
            pass(warning.minusMillis(1));
            assertThat(coliseum.told(idle)).doesNotContain(Coliseum.onScreen(ScriptText.EVENT_YOU_ARE_INACTIVE, 10));
            pass(Duration.ofMillis(1));
            assertThat(coliseum.told(idle)).contains(Coliseum.onScreen(ScriptText.EVENT_YOU_ARE_INACTIVE, 10));
            pass(end.minus(warning).minusMillis(1));
            assertThat(coliseum.ejected).isEmpty();
            heard.clear();
            coliseum.forgetWhatWasTold();
            pass(Duration.ofMillis(1));
            assertThat(coliseum.ejected).containsExactly(idle);
            assertThat(heard).containsExactly("leaving " + idle.getName() + " idle");
            assertThat(coliseum.isOn(idle)).isFalse();
            assertThat(coliseum.sideOf(idle)).isEqualTo(Team.NONE);
        }

        private void choose(List<Player> players) {
            idle = players.getFirst();
            other = players.get(1);
        }

        @Test
        void gettingUp_shouldCountALittleLonger_withoutSides() {
            choose(fight(ALONE, 4));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);

            assertWarnedAndPutOut(Duration.ofSeconds(80), Duration.ofSeconds(140));

            assertThat(coliseum.told(idle)).hasSize(2).startsWith(ScriptText.EVENT_KICKED_INACTIVE);
            assertThat(((MatchScoresShown) coliseum.told(idle).getLast()).phase())
                    .isEqualTo(MatchPhase.OVER);
            assertThat(coliseum.told(other))
                    .containsExactly(
                            ScreenTextShown.builder(ScriptText.EVENT_INACTIVE_PLAYER_OUT, Duration.ofSeconds(7))
                                    .player(idle.getName())
                                    .fade(true)
                                    .effect(true)
                                    .build());
        }

        @Test
        void gettingUpAgain_shouldBeginAnew() {
            choose(fight(ALONE, 4));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);
            pass(Duration.ofSeconds(30));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);

            assertWarnedAndPutOut(Duration.ofSeconds(80), Duration.ofSeconds(140));
        }

        @Test
        void nobody_shouldBeIdle_onceTheFightIsOver() {
            choose(fight(ALONE, 4));
            pass(ALONE.fight().minusSeconds(138));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);

            pass(Duration.ofSeconds(138));
            pass(Duration.ofSeconds(3));

            assertThat(coliseum.ejected).isEmpty();
        }
    }

    @Nested
    class TheResult {
        @Test
        void lastTenSeconds_shouldBeCounted() {
            final Player one = fight(ALONE, 4).getFirst();

            pass(ALONE.fight().minusSeconds(11));
            assertThat(coliseum.takeTold(one)).isEmpty();
            for (int left = 10; left > 0; left--) {
                pass(SECOND);
                assertThat(coliseum.takeTold(one)).containsExactly(number(left));
            }
            assertThat(heard).doesNotContain("over");
            pass(SECOND);
            assertThat(heard).endsWith("over");
        }

        @Test
        void best_shouldGetThePrize_withoutSides() {
            final List<Player> players = fight(ALONE, 4);
            coliseum.die(players.get(0), players.get(2));
            coliseum.die(players.get(1), players.get(2));
            coliseum.die(players.get(2), players.get(3));

            pass(ALONE.fight());

            coliseum.assertPaid(players.get(2), 1_000);
            for (int other : new int[] {0, 1, 3}) {
                coliseum.assertNotPaid(players.get(other));
            }
        }

        @Test
        void bestOfEquals_shouldBeWhoSignedUpFirst() {
            final List<Player> players = fight(ALONE, 4);
            coliseum.die(players.get(0), players.get(3));
            coliseum.die(players.get(0), players.get(1));

            pass(ALONE.fight());

            coliseum.assertPaid(players.get(1), 1_000);
            coliseum.assertNotPaid(players.get(3));
        }

        @Test
        void nobody_shouldGetThePrize_whenNobodyIsThereAnyMore() {
            final List<Player> players = fight(ALONE, 4);
            players.forEach(coliseum::leaveTheGame);

            pass(ALONE.fight());
            pass(Duration.ofSeconds(7));

            players.forEach(coliseum::assertNotPaid);
            assertThat(coliseum.isRunning()).isFalse();
        }

        @Test
        void end_shouldHoldEverybody_andLetTheDeadGetUpWhereTheyLie() {
            final List<Player> players = fight(LONG, 4);
            final Summon summon = coliseum.summonOf(players.getFirst());
            final Player dead = players.getLast();
            pass(LONG.fight().minusSeconds(5));
            coliseum.die(dead, null);
            clearInvocations(coliseum.movements);

            pass(Duration.ofSeconds(5));

            assertThat(coliseum.isDead(dead)).isFalse();
            verify(coliseum.movements, never()).teleportNear(any(), any(), anyInt());
            verify(coliseum.movements).hold(dead);
            verify(coliseum.movements).hold(summon);
            verify(coliseum.death).protect(summon);
        }

        @Test
        void wayHome_shouldFollowTheLastScores() {
            final List<Player> players = fight(ALONE, 4);
            final Player one = players.getFirst();
            pass(ALONE.fight());
            coliseum.forgetWhatWasTold();

            pass(Duration.ofMillis(3_499));
            assertThat(coliseum.told(one)).isEmpty();
            pass(Duration.ofMillis(1));
            final MatchScoresShown board = scores(MatchPhase.OVER, "P1", 0, "P2", 0, "P3", 0, "P4", 0);
            assertThat(coliseum.told(one)).containsExactly(board);
            pass(Duration.ofMillis(3_499));
            assertThat(coliseum.isRunning()).isTrue();
            pass(Duration.ofMillis(1));

            assertThat(coliseum.isRunning()).isFalse();
            assertThat(players).allSatisfy(player -> {
                assertThat(coliseum.isOn(player)).isFalse();
                assertThat(coliseum.sideOf(player)).isEqualTo(Team.NONE);
                verify(player, times(2)).leaveParty();
                verify(coliseum.movements, atLeast(1)).release(player);
                verify(coliseum.death, atLeast(1)).unprotect(player);
            });
            assertThat(coliseum.closing.values()).containsExactly(MINUTE);
            assertThat(coliseum.ejected).isEqualTo(players);
        }

        @Test
        void deathAfterTheMatch_shouldBeLikeAnyOther() {
            final Player player = fight(LONG, 4).getFirst();
            pass(LONG.fight());
            pass(Duration.ofSeconds(7));
            heard.clear();

            coliseum.die(player, null);

            assertThat(heard).isEmpty();
            assertThat(coliseum.clicksAWayBack(player)).isFalse();
        }
    }

    @Nested
    class AGameMasterEndsIt {
        private void assertEverybodyIsFree(List<Player> players, ArenaRules rules) {
            assertThat(players)
                    .noneMatch(coliseum::isRegistered)
                    .allSatisfy(player -> assertThat(coliseum.sideOf(player)).isEqualTo(Team.NONE));
            assertThat(lines()).endsWith(line(ScriptText.EVENT_CANCELED, rules));
            assertThat(coliseum.isRunning()).isFalse();
            final int told = lines().size();
            pass(Duration.ofHours(1));
            assertThat(lines()).hasSize(told);
        }

        @Test
        void cancel_shouldEndTheSignUp() {
            open(LONG);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);

            coliseum.cancel();

            assertThat(coliseum.npcs(MANAGER)).isEmpty();
            assertThat(heard).isEmpty();
            assertEverybodyIsFree(players, LONG);
        }

        @Test
        void cancel_shouldReleaseWhoWaits() {
            final List<Player> players = enterTheArena(ALONE, 4);
            final Player one = players.getFirst();
            coliseum.forgetWhatWasTold();

            coliseum.cancel();

            players.forEach(player -> {
                verify(coliseum.movements).release(player);
                verify(coliseum.death).unprotect(player);
            });
            assertThat(coliseum.told(one)).hasSize(1).allMatch(MatchScoresShown.class::isInstance);
            assertThat(coliseum.closing.values()).containsExactly(MINUTE);
            assertThat(coliseum.ejected).isEmpty();
            assertEverybodyIsFree(players, ALONE);
        }

        @Test
        void cancel_shouldEndAFight() {
            final List<Player> players = fight(ALONE, 4);

            coliseum.cancel();

            assertThat(heard).endsWith("over");
            assertEverybodyIsFree(players, ALONE);
        }

        @Test
        void nextMatch_shouldBeginFresh_afterOneThatWasCancelled() {
            final List<Player> players = fight(ALONE, 4);
            coliseum.die(players.getFirst(), players.getLast());
            coliseum.cancel();

            coliseum.begin();
            final Player one = coliseum.signUp(4, MANAGER).getFirst();
            pass(MINUTE);

            assertThat(coliseum.told(one)).endsWith(scores(MatchPhase.BEGINS, "P1", 0, "P2", 0, "P3", 0, "P4", 0));
        }
    }

    /** The world around the arena: players who sign up, die and come into a base, and what they are shown. Its time is that of the loop. */
    public static final class Coliseum implements AutoCloseable {
        public static final int BASE_OF_BLUE = 200_141;
        public static final int BASE_OF_RED = 200_142;

        public final Death death = mock(Death.class);
        public final Movements movements = mock(Movements.class);
        public final Speech speech = mock(Speech.class);
        public final ArenaEvents arena;
        public final ScriptPlay play;

        private final Spawns spawns = mock(Spawns.class);
        private final List<StartableEvent> events = new ArrayList<>();
        private final Map<Integer, ZoneType> zones = new HashMap<>();
        private final List<AutoCloseable> bound = new ArrayList<>();
        private final Map<WorldObject, Integer> reflections = new IdentityHashMap<>();
        private final Map<WorldObject, Location> places = new IdentityHashMap<>();
        private final Map<Player, List<Object>> told = new IdentityHashMap<>();
        private final Map<Npc, Location> npcs = new LinkedHashMap<>();
        private final Set<Creature> dead = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Map<Player, Party> parties = new IdentityHashMap<>();
        private final List<List<Party>> channels = new ArrayList<>();
        private final Map<Integer, Duration> closing = new HashMap<>();
        private final List<Integer> opened = new ArrayList<>();
        private final List<Player> ejected = new ArrayList<>();
        private final List<Player> everybody = new ArrayList<>();
        private final MockedStatic<Items> items;
        private int nextReflection = 7;
        private int lastReflection;
        private int lowestLevel;
        private int template;

        private final class Starts extends EventStarts {
            @Override
            public boolean define(ScriptRegistration on, StartableEvent event) {
                events.add(event);
                return super.define(on, event);
            }
        }

        public Coliseum(Function<ArenaEvents, Script> script) {
            stubTheStatics();
            items = bind(mockStatic(Items.class));
            stubTheServices();
            final Reflections made = mock(Reflections.class);
            when(made.open(anyInt())).thenAnswer(call -> {
                template = call.getArgument(0);
                return reflection();
            });
            arena = new ArenaEvents(death, new Starts(), movements, made, spawns, speech, ScriptPlay.timers());
            play = new ScriptPlay(script.apply(arena));
        }

        private <T extends AutoCloseable> T bind(T one) {
            bound.add(one);
            return one;
        }

        private void stubTheStatics() {
            final ZoneManager manager = mock(ZoneManager.class);
            when(manager.getZoneById(anyInt())).thenAnswer(call -> zone(call.getArgument(0)));
            bind(mockStatic(ZoneManager.class)).when(ZoneManager::getInstance).thenReturn(manager);

            bind(mockStatic(EventEntry.class))
                    .when(() -> EventEntry.canRegister(any(), any(), anyInt()))
                    .thenAnswer(call -> {
                        lowestLevel = call.getArgument(2);
                        return !call.<Set<Player>>getArgument(1).contains(call.<Player>getArgument(0));
                    });

            final MockedStatic<Replication> around = bind(mockStatic(Replication.class));
            around.when(() -> Replication.tell(ArgumentMatchers.<Iterable<Player>>any(), any()))
                    .thenAnswer(call -> {
                        call.<Iterable<Player>>getArgument(0)
                                .forEach(player -> told.get(player).add(call.getArgument(1)));
                        return null;
                    });
            around.when(() -> Replication.emit(any(), any())).thenAnswer(call -> {
                if (call.getArgument(0) instanceof Player player) {
                    told.get(player).add(call.getArgument(1));
                }
                return null;
            });

            final Skill firework = mock(Skill.class);
            when(firework.getId()).thenReturn(CommonSkill.FIREWORK.getId());
            when(firework.getLevel()).thenReturn(1);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(eq(CommonSkill.FIREWORK.getId()), anyInt())).thenReturn(firework);
            bind(mockStatic(SkillData.class)).when(SkillData::getInstance).thenReturn(skills);
            // A skill is looked up once for the whole JVM.
            bind(Coliseum::forgetTheFirework);

            bind(mockConstruction(CommandChannel.class, (channel, made) -> {
                final List<Party> joined = new ArrayList<>();
                joined.add(parties.get((Player) made.arguments().getFirst()));
                channels.add(joined);
                doAnswer(call -> joined.add(call.getArgument(0))).when(channel).addParty(any());
            }));
            bind(mockConstruction(Party.class));
        }

        private static void forgetTheFirework() {
            final Object holder = ReflectionTestUtils.getField(CommonSkill.FIREWORK, "holder");
            ReflectionTestUtils.setField(holder, "skill", null);
        }

        private void stubTheServices() {
            when(spawns.spawn(anyInt(), any())).thenAnswer(call -> npc(call.getArgument(0), call.getArgument(1), 0));
            when(spawns.spawn(anyInt(), any(), anyInt()))
                    .thenAnswer(call -> npc(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
            doAnswer(call -> npcs.remove(call.<Npc>getArgument(0))).when(spawns).despawn(any());
            doAnswer(call -> {
                        final WorldObject who = call.getArgument(0);
                        final Location place = call.getArgument(1);
                        assertThat(call.<Integer>getArgument(2)).isEqualTo(50);
                        places.put(who, new Location(place.getX(), place.getY(), place.getZ()));
                        reflections.put(who, place.getInstanceId());
                        if (who instanceof Player player && PendingRevivals.isPending(player)) {
                            PendingRevivals.end(player);
                            dead.remove(player);
                        }
                        return null;
                    })
                    .when(movements)
                    .teleportNear(any(), any(), anyInt());
        }

        private Npc npc(int npcId, Location place, int reflection) {
            final Npc npc = play.npc(npcId);
            when(npc.isInInstance()).thenReturn(reflection != 0);
            when(npc.getInstanceId()).thenReturn(reflection);
            npcs.put(npc, place);
            return npc;
        }

        private ZoneType zone(int zoneId) {
            return zones.computeIfAbsent(zoneId, _ -> {
                final ZoneType zone = new PeaceZone(zoneId);
                final ZoneForm form = mock(ZoneForm.class);
                when(form.getRandomPoint()).thenReturn(pointOf(zoneId));
                zone.setZone(form);
                return zone;
            });
        }

        /** Whichever point of the zone is drawn, it is this one. */
        public static Location pointOf(int zoneId) {
            return new Location(zoneId, 1, 2);
        }

        private InstanceWorld reflection() {
            final int number = nextReflection++;
            lastReflection = number;
            final InstanceWorld world = mock(InstanceWorld.class);
            when(world.getInstanceId()).thenReturn(number);
            doAnswer(call -> {
                        for (Player player : everybody) {
                            if (reflectionOf(player) == number) {
                                told.get(player).add(call.getArgument(0));
                            }
                        }
                        return null;
                    })
                    .when(world)
                    .tell(any());
            doAnswer(call -> opened.add(call.getArgument(0))).when(world).openDoor(anyInt());
            doAnswer(call -> opened.remove(call.<Integer>getArgument(0)))
                    .when(world)
                    .closeDoor(anyInt());
            doAnswer(call -> closing.put(number, call.getArgument(0)))
                    .when(world)
                    .closeIn(any());
            doAnswer(call -> {
                        reflections.put(call.getArgument(0), 0);
                        return ejected.add(call.getArgument(0));
                    })
                    .when(world)
                    .ejectPlayer(any());
            when(world.getNpcs(any(int[].class)))
                    .thenAnswer(call -> npcs.keySet().stream()
                            .filter(npc -> npc.getInstanceId() == number)
                            .filter(npc -> Stream.of(call.getArguments()).anyMatch(id -> npc.getId() == (int) id))
                            .toList());
            return world;
        }

        private int reflectionOf(WorldObject one) {
            return reflections.getOrDefault(one, 0);
        }

        public Player player(String name) {
            final Player player = play.player();
            when(player.getName()).thenReturn(name);
            when(player.getObjectId()).thenReturn(1_000 + everybody.size());
            when(player.isOnlineInt()).thenReturn(1);
            when(player.controller()).thenReturn(player);
            when(player.isDead()).thenAnswer(_ -> dead.contains(player));
            when(player.getInstanceId()).thenAnswer(_ -> reflectionOf(player));
            when(player.getParty()).thenAnswer(_ -> parties.get(player));
            doAnswer(_ -> dead.remove(player)).when(player).doRevive();
            doAnswer(call -> parties.put(player, call.getArgument(0)))
                    .when(player)
                    .joinParty(any());
            doAnswer(_ -> parties.remove(player)).when(player).leaveParty();
            doAnswer(call -> told.get(player).add(call.getArgument(0)))
                    .when(player)
                    .tell(any(ViewEvent.class));
            doAnswer(call -> told.get(player).add(call.getArgument(0)))
                    .when(player)
                    .tell(any(TextKey.class));
            told.put(player, new ArrayList<>());
            everybody.add(player);
            return player;
        }

        public Summon summonOf(Player owner) {
            final Summon summon = mock(Summon.class);
            ReflectionTestUtils.setField(summon, "owner", owner);
            when(summon.controller()).thenReturn(owner);
            when(summon.getOwner()).thenReturn(owner);
            when(summon.getInstanceId()).thenAnswer(_ -> reflectionOf(owner));
            when(owner.getSummon()).thenReturn(summon);
            return summon;
        }

        public void begin(int game) {
            WorldLoopExtension.runInPass(() -> {
                assertThat(events.get(game).isRunning()).isFalse();
                events.get(game).begin();
            });
        }

        public void begin() {
            begin(0);
        }

        /** As a game master does, who is told when nothing runs. */
        public void cancel() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(events.getFirst().isRunning()).isTrue();
                events.getFirst().cancel();
            });
        }

        public boolean isRunning() {
            return WorldLoopExtension.callInPass(() -> events.getFirst().isRunning());
        }

        /** The one in Giran first, then those in the bases. */
        public List<Npc> npcs(int npcId) {
            return npcs.keySet().stream().filter(npc -> npc.getId() == npcId).toList();
        }

        public Location placeOf(Npc npc) {
            return npcs.get(npc);
        }

        public void signUp(Player player, int manager) {
            play.click(player, npcs(manager).getFirst(), "Participate");
        }

        /** So many players have signed up, in the order of their names. */
        public List<Player> signUp(int count, int manager) {
            final List<Player> players = IntStream.rangeClosed(1, count)
                    .mapToObj(number -> player("P" + number))
                    .toList();
            players.forEach(player -> signUp(player, manager));
            return players;
        }

        public void die(Player player, Creature killer) {
            WorldLoopExtension.runInPass(() -> {
                dead.add(player);
                arena.on(new CreatureDied(player, killer));
            });
        }

        /** The dead picks a way back. */
        public boolean clicksAWayBack(Player player) {
            return WorldLoopExtension.callInPass(() -> EventPlayers.raise(player));
        }

        public void leaveTheGame(Player player) {
            WorldLoopExtension.runInPass(() -> arena.leaving(player));
            reflections.put(player, 0);
        }

        public void enter(Creature creature, int zoneId) {
            happen(zoneId, EventType.ON_CREATURE_ZONE_ENTER, new OnCreatureZoneEnter(creature, zone(zoneId)));
        }

        public void exit(Creature creature, int zoneId) {
            happen(zoneId, EventType.ON_CREATURE_ZONE_EXIT, new OnCreatureZoneExit(creature, zone(zoneId)));
        }

        private void happen(int zoneId, EventType type, IBaseEvent event) {
            WorldLoopExtension.runInPass(
                    () -> zone(zoneId).getListeners(type).forEach(listener -> listener.executeEvent(event, null)));
            play.pass(Duration.ZERO);
        }

        /** That the last one who signed up was asked for. */
        public int lowestLevel() {
            return lowestLevel;
        }

        /** Of the last reflection. */
        public int template() {
            return template;
        }

        public Location placeOf(Creature one) {
            return places.get(one);
        }

        public boolean isInTheArena(Player player) {
            return reflectionOf(player) == lastReflection;
        }

        public Team sideOf(Player player) {
            return WorldLoopExtension.callInPass(() -> Teams.of(player));
        }

        public List<Player> playersOf(Team side, Collection<Player> players) {
            return players.stream().filter(player -> sideOf(player) == side).toList();
        }

        public boolean isDead(Player player) {
            return dead.contains(player);
        }

        public boolean isOn(Player player) {
            return WorldLoopExtension.callInPass(() -> EventPlayers.isOn(player));
        }

        public boolean isSolo(Player player) {
            return WorldLoopExtension.callInPass(() -> EventPlayers.isSolo(player));
        }

        public boolean isRegistered(Player player) {
            return WorldLoopExtension.callInPass(() -> EventPlayers.isRegistered(player));
        }

        public List<Object> told(Player player) {
            return told.get(player);
        }

        /** What the player has been told since the last question. */
        public List<Object> takeTold(Player player) {
            final List<Object> news = List.copyOf(told.get(player));
            told.get(player).clear();
            return news;
        }

        public void forgetWhatWasTold() {
            told.values().forEach(List::clear);
        }

        public void assertPaid(Player player, long adena) {
            items.verify(() -> Items.grant(ItemProcessType.REWARD, player, 57, adena, null));
        }

        public void assertNotPaid(Player player) {
            items.verify(() -> Items.grant(any(), eq(player), anyInt(), anyLong(), any()), never());
        }

        public static ScreenTextShown onScreen(ScriptText key, int seconds) {
            return ScreenTextShown.builder(key, Duration.ofSeconds(seconds))
                    .fade(true)
                    .build();
        }

        @Override
        public void close() {
            if (play != null) {
                play.close();
            }
            for (AutoCloseable one : bound.reversed()) {
                try {
                    one.close();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }
}
