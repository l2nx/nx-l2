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
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.chat.view.TimerShown;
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
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown.Score;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.casting.Casting;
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
import java.util.stream.Collectors;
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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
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
    private static final Location OF_BLUE = new Location(1_000, 0, 0);
    private static final Location OF_RED = new Location(2_000, 0, 0);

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
    private static final ArenaRules WITH_SIDES = ALONE.toBuilder()
            .name(ScriptText.NAME_OF_TVT)
            .signUp(Duration.ofMinutes(10))
            .gathering(MINUTE)
            .fight(Duration.ofMinutes(20))
            .places(Map.of(Team.BLUE, () -> OF_BLUE, Team.RED, () -> OF_RED))
            .lineInTheBaseOfTheEnemy(Duration.ofSeconds(9))
            .build();

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final List<String> heard = new ArrayList<>();
    private Coliseum coliseum;

    /** Gives a point for the kill of an enemy, and remembers what it was told. */
    private final class Game implements ArenaGame {
        @Override
        public void begun(ArenaMatch match) {
            heard.add("begun");
        }

        @Override
        public void died(ArenaMatch match, Player dead, Player killer) {
            heard.add("died " + dead.getName() + " by " + (killer == null ? null : killer.getName()));
            if ((killer != null) && (match.sideOf(killer) != match.sideOf(dead))) {
                match.addPoint(match.sideOf(killer));
            }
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

    private List<Player> blue(List<Player> players) {
        return coliseum.playersOf(Team.BLUE, players);
    }

    private List<Player> red(List<Player> players) {
        return coliseum.playersOf(Team.RED, players);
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

    private static TimerShown noClock(Player player) {
        return TimerShown.down(player, 0, 0, NpcStringId.TIME_REMAINING);
    }

    private static ScreenLineShown number(int number) {
        return ScreenLineShown.of(String.valueOf(number), Duration.ofSeconds(4)).fading();
    }

    private static List<ArenaRules> bothKinds() {
        return List.of(ALONE, WITH_SIDES);
    }

    @Nested
    class TheSignUp {
        @Test
        void begin_shouldCallForPlayers_againInTheLastFiveMinutes() {
            open(WITH_SIDES);
            coliseum.begin();
            assertThat(lines())
                    .containsExactly(call(WITH_SIDES, 10), line(ScriptText.EVENT_REGISTER_IN_GIRAN, WITH_SIDES));

            pass(MINUTE.multipliedBy(5).minusMillis(1));
            assertThat(lines()).hasSize(2);
            pass(Duration.ofMillis(1));
            for (int minutes = 5; minutes > 0; minutes--) {
                assertThat(lines()).hasSize(8 - minutes).endsWith(call(WITH_SIDES, minutes));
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
            open(WITH_SIDES);
            coliseum.begin();
            final Npc manager = coliseum.npcs(MANAGER).getFirst();
            assertThat(coliseum.placeOf(manager)).isEqualTo(IN_GIRAN);

            pass(WITH_SIDES.signUp());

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
            open(WITH_SIDES);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(3, MANAGER);

            pass(WITH_SIDES.signUp());

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, WITH_SIDES));
            assertThat(players).noneMatch(coliseum::isRegistered);
            assertThat(coliseum.isRunning()).isFalse();
        }

        @ParameterizedTest(name = "connection: {0}")
        @ValueSource(ints = {0, 2})
        void match_shouldNotCountWhoHasLostTheConnection(int state) {
            open(WITH_SIDES);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);
            when(players.getFirst().isOnlineInt()).thenReturn(state);

            pass(WITH_SIDES.signUp());

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, WITH_SIDES));
            assertThat(coliseum.isRegistered(players.getFirst())).isFalse();
        }

        @Test
        void match_shouldNotCountWhoHasLeftTheGame() {
            open(WITH_SIDES);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);

            coliseum.leaveTheGame(players.getFirst());
            pass(WITH_SIDES.signUp());

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS, WITH_SIDES));
            assertThat(heard).isEmpty();
        }

        @Test
        void deathOnTheList_shouldBeLikeAnyOther() {
            open(WITH_SIDES);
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
            order.verify(addresses).registerEvent(MANAGER);
            order.verify(addresses).clear(MANAGER);
            when(addresses.tryAddPlayer(MANAGER, player, 1)).thenReturn(left);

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

            verify(addresses).removePlayer(MANAGER, player);
        }

        @Test
        void eachGame_shouldCountThePlayersOfAnAddressForItself() {
            final int other = MANAGER + 1;
            open(ALONE, ALONE.toBuilder().manager(other).build());
            final AntiFeedManager real = new AntiFeedManager() {};
            coliseum.bind(mockStatic(AntiFeedManager.class))
                    .when(AntiFeedManager::getInstance)
                    .thenReturn(real);
            coliseum.bind(perAddress);
            final GameClient client = mock(GameClient.class);
            when(client.getIp()).thenReturn("10.0.0.1");
            final Player first = coliseum.player("First");
            final Player second = coliseum.player("Second");
            when(first.getClient()).thenReturn(client);
            when(second.getClient()).thenReturn(client);

            coliseum.begin(0);
            coliseum.signUp(first, MANAGER);
            coliseum.begin(1);
            coliseum.signUp(second, MANAGER);
            coliseum.signUp(second, other);

            assertThat(coliseum.play.pagesOf(second))
                    .containsExactly("registration-ip.html", "registration-success.html");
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

        /** Of an odd number chance gives one side one more. */
        @Test
        void arrival_shouldDivideThePlayersByTurns() {
            final List<Player> players = enterTheArena(WITH_SIDES, 5);

            assertThat(List.of(blue(players).size(), red(players).size())).containsExactlyInAnyOrder(2, 3);
            assertThat(blue(players))
                    .allSatisfy(player -> assertThat(coliseum.placeOf(player)).isEqualTo(OF_BLUE));
            assertThat(red(players))
                    .allSatisfy(player -> assertThat(coliseum.placeOf(player)).isEqualTo(OF_RED));
            assertThat(players).allMatch(coliseum::isOn).noneMatch(coliseum::isSolo);
            verify(coliseum.movements, never()).hold(any());
        }

        @ParameterizedTest(name = "a team of {0}")
        @CsvSource({"2, 1, 0", "7, 1, 0", "8, 2, 1", "12, 2, 1"})
        void arrival_shouldFormParties_andAChannelOverSeveral(int size, int parties, int channels) {
            final List<Player> players = enterTheArena(WITH_SIDES, size * 2);

            for (List<Player> team : List.of(blue(players), red(players))) {
                assertThat(team).hasSize(size);
                final Map<Party, Long> members =
                        team.stream().collect(Collectors.groupingBy(Player::getParty, Collectors.counting()));
                assertThat(members).hasSize(parties);
                assertThat(members.values()).contains((long) Math.min(size, 7));
            }
            assertThat(coliseum.channels)
                    .hasSize(channels * 2)
                    .allSatisfy(channel -> assertThat(channel).hasSize(2));
        }

        @Test
        void managers_shouldStandInBothBases_for21Minutes() {
            enterTheArena(WITH_SIDES, 4);

            assertThat(coliseum.npcs(MANAGER))
                    .extracting(coliseum::placeOf)
                    .containsExactly(
                            new Location(147_450, 46_913, -3_400, 49_000),
                            new Location(151_545, 46_528, -3_400, 16_000));
            pass(WITH_SIDES.gathering());
            pass(WITH_SIDES.fight().minusMillis(1));
            assertThat(coliseum.npcs(MANAGER)).hasSize(2);
            pass(Duration.ofMillis(1));
            assertThat(coliseum.npcs(MANAGER)).isEmpty();
        }

        @Test
        void managerInABase_shouldServeOnlyWhoIsInTheMatch() {
            final List<Player> players = enterTheArena(WITH_SIDES, 4);
            final Player stranger = coliseum.player("Stranger");
            final Npc manager = coliseum.npcs(MANAGER).getFirst();
            final MockedStatic<EventBuffs> buffs = coliseum.bind(mockStatic(EventBuffs.class));

            coliseum.play.firstTalk(players.getFirst(), manager);
            coliseum.play.click(players.getFirst(), manager, "BuffHeal");
            coliseum.play.firstTalk(stranger, manager);
            buffs.when(() -> EventBuffs.buffHeal(manager, players.getFirst())).thenReturn(true);
            coliseum.play.click(players.getFirst(), manager, "BuffHeal");

            assertThat(coliseum.play.pagesOf(players.getFirst()))
                    .containsExactly("registration-success.html", "manager-buffheal.html", "manager-combat.html");
            assertThat(coliseum.play.pagesOf(stranger)).isEmpty();
        }

        @Test
        void screen_shouldShowTheBoard_andTheLastFiveSeconds() {
            final List<Player> players = enterTheArena(WITH_SIDES, 4);
            final Player one = players.getFirst();
            assertThat(coliseum.takeTold(one))
                    .containsExactly(scores(MatchPhase.BEGINS, "P1", 0, "P2", 0, "P3", 0, "P4", 0));

            pass(WITH_SIDES.gathering().minusSeconds(6));
            assertThat(coliseum.takeTold(one)).isEmpty();
            for (int left = 5; left > 0; left--) {
                pass(SECOND);
                assertThat(coliseum.takeTold(one)).containsExactly(number(left));
            }
            pass(SECOND);

            assertThat(coliseum.takeTold(one))
                    .containsExactly(
                            TimerShown.down(one, 1_200, 10, NpcStringId.TIME_REMAINING),
                            withEffect(ScriptText.EVENT_FIGHT_BEGINS, 5));
            assertThat(heard).containsExactly("begun");
        }

        @Test
        void doorsOfTheBases_shouldBeOpenDuringTheFight() {
            enterTheArena(WITH_SIDES, 4);
            assertThat(coliseum.opened).isEmpty();

            pass(WITH_SIDES.gathering());
            assertThat(coliseum.opened).containsExactlyInAnyOrder(24_190_002, 24_190_003);
            pass(WITH_SIDES.fight());

            assertThat(coliseum.opened).isEmpty();
        }

        @Test
        void gameWithoutSides_shouldHaveNeitherDoorsNorAClock() {
            final List<Player> players = enterTheArena(ALONE, 4);
            coliseum.forgetWhatWasTold();

            pass(ALONE.gathering());

            assertThat(coliseum.opened).isEmpty();
            assertThat(coliseum.told(players.getFirst()))
                    .endsWith(withEffect(ScriptText.EVENT_FIGHT_BEGINS, 5))
                    .noneMatch(TimerShown.class::isInstance);
        }
    }

    /** Who has caused the death, and whether that counts. */
    private enum By {
        NOBODY(false, false),
        A_STRANGER(false, false),
        AN_ENEMY(true, true),
        THE_SUMMON_OF_AN_ENEMY(true, true),
        ONE_OF_THE_OWN_SIDE(true, false);

        private final boolean countsAlone;
        private final boolean countsForASide;

        By(boolean countsAlone, boolean countsForASide) {
            this.countsAlone = countsAlone;
            this.countsForASide = countsForASide;
        }
    }

    @Nested
    class ADeath {
        private static Stream<Arguments> causes() {
            return bothKinds().stream().flatMap(rules -> Stream.of(By.values()).map(by -> Arguments.of(rules, by)));
        }

        @ParameterizedTest(name = "{1}")
        @MethodSource("causes")
        void death_shouldCountForTheKiller_andTheDeadShouldAlwaysGetUp(ArenaRules rules, By by) {
            final List<Player> players = fight(rules, 4);
            final Player dead = players.getFirst();
            final Player enemy = rules == ALONE
                    ? players.getLast()
                    : players.stream()
                            .filter(player -> coliseum.sideOf(player) != coliseum.sideOf(dead))
                            .findFirst()
                            .orElseThrow();
            final Player mate = players.stream()
                    .filter(player -> (player != dead) && (coliseum.sideOf(player) == coliseum.sideOf(dead)))
                    .findFirst()
                    .orElseThrow();
            final Creature killer = switch (by) {
                case NOBODY -> null;
                case A_STRANGER -> coliseum.player("Stranger");
                case AN_ENEMY -> enemy;
                case THE_SUMMON_OF_AN_ENEMY -> coliseum.summonOf(enemy);
                case ONE_OF_THE_OWN_SIDE -> mate;
            };

            coliseum.die(dead, killer);

            final boolean counts = rules == ALONE ? by.countsAlone : by.countsForASide;
            final Player credited = by == By.ONE_OF_THE_OWN_SIDE ? mate : enemy;
            assertThat(coliseum.told(mate))
                    .filteredOn(MatchScoresShown.class::isInstance)
                    .hasSize(counts ? 1 : 0);
            if (counts) {
                assertThat(coliseum.told(mate))
                        .filteredOn(MatchScoresShown.class::isInstance)
                        .allSatisfy(shown -> assertThat(
                                        ((MatchScoresShown) shown).scores().getFirst())
                                .isEqualTo(new Score(credited.getName(), 1)));
            }
            pass(Duration.ofSeconds(10).minusMillis(1));
            assertThat(coliseum.isDead(dead)).isTrue();
            pass(Duration.ofMillis(1));
            assertThat(coliseum.isDead(dead)).isFalse();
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

        @Test
        void deathByTheOwnHand_shouldCountForNobody() {
            final List<Player> players = fight(ALONE, 4);
            final Player dead = players.getLast();
            heard.clear();

            coliseum.die(dead, dead);
            pass(ALONE.fight());

            assertThat(heard).startsWith("died P4 by null");
            coliseum.assertNotPaid(dead);
            coliseum.assertPaid(players.getFirst(), ALONE.prize());
        }

        @Test
        void dead_shouldGetUpAtTheOwnPlace_asAGhost() {
            final List<Player> players = fight(WITH_SIDES, 4);
            final Player dead = red(players).getFirst();
            clearInvocations(coliseum.movements);

            coliseum.die(dead, null);
            pass(Duration.ofSeconds(10));

            verify(coliseum.movements).teleportNear(eq(dead), any(), eq(50));
            assertThat(coliseum.placeOf(dead)).isEqualTo(OF_RED);
            verify(coliseum.casting).strike(dead, dead, new SkillHolder(100_000, 1));
        }

        @Test
        void dead_shouldGetUpWithoutTheGhost_inAGameWithoutSides() {
            final Player dead = fight(ALONE, 4).getFirst();

            coliseum.die(dead, null);
            pass(Duration.ofSeconds(10));

            assertThat(coliseum.isDead(dead)).isFalse();
            verifyNoInteractions(coliseum.casting);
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
            open(WITH_SIDES);
            coliseum.begin();
            final Player dead = coliseum.signUp(4, MANAGER).getFirst();
            coliseum.die(dead, null);
            pass(WITH_SIDES.signUp());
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

        private int ownBase(Player player) {
            return coliseum.sideOf(player) == Team.BLUE ? Coliseum.BASE_OF_BLUE : Coliseum.BASE_OF_RED;
        }

        @Test
        void comingIntoTheBase_shouldCountLonger_duringTheWait() {
            choose(enterTheArena(WITH_SIDES, 6));
            coliseum.enter(idle, ownBase(idle));

            assertWarnedAndPutOut(MINUTE.multipliedBy(2), MINUTE.multipliedBy(3));

            assertThat(coliseum.told(idle))
                    .startsWith(ScriptText.EVENT_KICKED_INACTIVE, noClock(idle))
                    .hasSize(3);
            assertThat(((MatchScoresShown) coliseum.told(idle).getLast()).phase())
                    .isEqualTo(MatchPhase.OVER);
            assertThat(coliseum.told(other))
                    .containsExactly(
                            ScreenTextShown.builder(ScriptText.EVENT_INACTIVE_PLAYER_OUT, Duration.ofSeconds(7))
                                    .player(idle.getName())
                                    .fade(true)
                                    .effect(true)
                                    .build());
            assertThat(idle.getParty()).isNull();
            assertThat(other.getParty()).isNotNull();
        }

        @Test
        void comingIntoTheBase_shouldCount_duringTheFight() {
            choose(fight(WITH_SIDES, 6));
            coliseum.enter(idle, ownBase(idle));

            assertWarnedAndPutOut(MINUTE, MINUTE.multipliedBy(2));
        }

        @Test
        void gettingUp_shouldCount_duringTheFight() {
            choose(fight(WITH_SIDES, 6));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);

            assertWarnedAndPutOut(MINUTE, MINUTE.multipliedBy(2));
        }

        @Test
        void gettingUp_shouldCountALittleLonger_withoutSides() {
            choose(fight(ALONE, 4));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);

            assertWarnedAndPutOut(Duration.ofSeconds(80), Duration.ofSeconds(140));

            assertThat(coliseum.told(idle)).hasSize(2).startsWith(ScriptText.EVENT_KICKED_INACTIVE);
        }

        @ParameterizedTest(name = "fights: {0}")
        @ValueSource(booleans = {true, false})
        void firstStepOrBlow_shouldEndIt_withoutSides(boolean fights) {
            choose(fight(ALONE, 4));
            coliseum.die(idle, null);
            coliseum.clicksAWayBack(idle);
            pass(Duration.ofSeconds(50));

            if (fights) {
                when(idle.isInCombat()).thenReturn(true);
                pass(Duration.ofSeconds(15));
                when(idle.isInCombat()).thenReturn(false);
            } else {
                when(idle.calculateDistance2D(any())).thenReturn(51.0);
            }
            coliseum.forgetWhatWasTold();
            pass(MINUTE.multipliedBy(2).minusSeconds(20));

            assertThat(coliseum.ejected).isEmpty();
            assertThat(coliseum.told(idle)).doesNotContain(Coliseum.onScreen(ScriptText.EVENT_YOU_ARE_INACTIVE, 10));
        }

        @Test
        void leavingABase_shouldEndIt_andTheGhost() {
            choose(fight(WITH_SIDES, 6));
            coliseum.enter(idle, ownBase(idle));
            pass(Duration.ofSeconds(50));

            coliseum.exit(idle, ownBase(idle));
            pass(MINUTE.multipliedBy(5));

            assertThat(coliseum.ejected).isEmpty();
            assertThat(coliseum.told(idle)).isEmpty();
            verify(coliseum.casting).end(idle, new SkillHolder(100_000, 1));
        }

        @Test
        void comingAgain_shouldBeginAnew() {
            choose(fight(WITH_SIDES, 6));
            coliseum.enter(idle, ownBase(idle));
            pass(Duration.ofSeconds(50));
            coliseum.enter(idle, ownBase(idle));

            assertWarnedAndPutOut(MINUTE, MINUTE.multipliedBy(2));
        }

        @Test
        void nobody_shouldBeIdle_onceTheFightIsOver() {
            choose(fight(WITH_SIDES, 6));
            pass(WITH_SIDES.fight().minusSeconds(118));
            coliseum.enter(idle, ownBase(idle));

            pass(Duration.ofSeconds(118));
            pass(Duration.ofSeconds(3));

            assertThat(coliseum.ejected).isEmpty();
        }
    }

    @Nested
    class TheBases {
        private List<Player> players;
        private Player blue;

        private void fightBegins() {
            players = fight(WITH_SIDES, 4);
            blue = blue(players).getFirst();
            clearInvocations(coliseum.movements);
        }

        @Test
        void enemy_shouldGoBackToTheOwnPlace() {
            fightBegins();

            coliseum.enter(blue, Coliseum.BASE_OF_RED);

            verify(coliseum.movements).teleportNear(eq(blue), any(), eq(50));
            assertThat(coliseum.placeOf(blue)).isEqualTo(OF_BLUE);
            assertThat(coliseum.told(blue)).containsExactly(Coliseum.onScreen(ScriptText.EVENT_ENEMY_HEADQUARTERS, 9));
        }

        @Test
        void summonOfAnEnemy_shouldGoBackAlone() {
            fightBegins();
            final Summon summon = coliseum.summonOf(blue);

            coliseum.enter(summon, Coliseum.BASE_OF_RED);

            assertThat(coliseum.placeOf(summon)).isEqualTo(OF_BLUE);
            verify(coliseum.movements, never()).teleportNear(eq(blue), any(), anyInt());
            assertThat(coliseum.told(blue)).containsExactly(Coliseum.onScreen(ScriptText.EVENT_ENEMY_HEADQUARTERS, 9));
        }

        @Test
        void ownSide_shouldComeAndGo() {
            fightBegins();
            final Summon summon = coliseum.summonOf(blue);

            coliseum.enter(blue, Coliseum.BASE_OF_BLUE);
            coliseum.enter(summon, Coliseum.BASE_OF_BLUE);
            coliseum.exit(summon, Coliseum.BASE_OF_BLUE);

            verifyNoInteractions(coliseum.movements);
            assertThat(coliseum.told(blue)).isEmpty();
        }

        /** In the open world the Coliseum is a place like any other. */
        @Test
        void whoIsNotInTheMatch_shouldNotBeLookedAt() {
            fightBegins();
            final Player stranger = coliseum.player("Stranger");

            coliseum.enter(stranger, Coliseum.BASE_OF_RED);
            coliseum.exit(stranger, Coliseum.BASE_OF_RED);
            coliseum.reflections.put(blue, 0);
            coliseum.enter(blue, Coliseum.BASE_OF_RED);

            verifyNoInteractions(coliseum.movements);
        }
    }

    @Nested
    class AnEmptyTeam {
        private List<Player> players;
        private Player last;
        private Team losers;

        /** One side has one player, who is the last one of it. */
        private void begin(boolean fighting) {
            players = fighting ? fight(WITH_SIDES, 5) : enterTheArena(WITH_SIDES, 5);
            losers = blue(players).size() == 2 ? Team.BLUE : Team.RED;
            final List<Player> few = coliseum.playersOf(losers, players);
            coliseum.leaveTheGame(few.getFirst());
            last = few.getLast();
            coliseum.forgetWhatWasTold();
        }

        private Player winner() {
            return players.stream()
                    .filter(player -> coliseum.isOn(player) && (coliseum.sideOf(player) != losers))
                    .findFirst()
                    .orElseThrow();
        }

        private ScreenTextShown victory() {
            return withEffect(
                    losers == Team.BLUE ? ScriptText.EVENT_RED_WINS_BY_FORFEIT : ScriptText.EVENT_BLUE_WINS_BY_FORFEIT,
                    7);
        }

        @ParameterizedTest(name = "during the fight: {0}")
        @ValueSource(booleans = {true, false})
        void otherSide_shouldWinAfterTenSeconds(boolean fighting) {
            begin(fighting);
            final Player winner = winner();

            coliseum.leaveTheGame(last);
            assertThat(coliseum.takeTold(winner)).containsExactly(withEffect(ScriptText.EVENT_ENEMY_GIVES_UP, 7));
            pass(Duration.ofSeconds(10).minusMillis(1));
            assertThat(coliseum.told(winner)).isEmpty();
            pass(Duration.ofMillis(1));

            assertThat(coliseum.told(winner)).startsWith(victory());
            coliseum.assertPaid(winner, 1_000);
            assertThat(heard).endsWith("over");
        }

        /** In its last five seconds as well. */
        @Test
        void fight_shouldNotBegin_onceASideHasGivenUp() {
            begin(false);
            final Player winner = winner();
            pass(WITH_SIDES.gathering().minusSeconds(3));
            coliseum.leaveTheGame(last);
            coliseum.forgetWhatWasTold();

            pass(Duration.ofSeconds(10));
            pass(Duration.ofSeconds(7));

            assertThat(heard).doesNotContain("begun");
            assertThat(coliseum.told(winner)).contains(victory()).noneMatch(ScreenLineShown.class::isInstance);
            assertThat(coliseum.isRunning()).isFalse();
        }

        @Test
        void side_shouldGiveUpOnce_whenTheOtherOneLeavesToo() {
            begin(true);
            coliseum.leaveTheGame(last);
            final Player next = winner();
            final Player stays = players.stream()
                    .filter(player -> coliseum.isOn(player) && coliseum.isInTheArena(player) && (player != next))
                    .findFirst()
                    .orElseThrow();
            pass(Duration.ofSeconds(5));
            coliseum.forgetWhatWasTold();

            coliseum.leaveTheGame(next);
            assertThat(coliseum.told(stays)).isEmpty();
            pass(Duration.ofSeconds(5));

            assertThat(coliseum.told(stays)).contains(victory());
        }

        @Test
        void side_shouldGiveUp_whenItsLastOneIsIdle() {
            begin(true);
            final Player winner = winner();
            coliseum.die(last, null);
            coliseum.clicksAWayBack(last);

            pass(MINUTE.multipliedBy(2));

            assertThat(coliseum.told(winner)).containsExactly(withEffect(ScriptText.EVENT_ENEMY_GIVES_UP, 7));
        }

        @Test
        void whoLeaves_shouldLoseTheClock_andTheGameShouldHearOfIt() {
            begin(true);
            heard.clear();

            coliseum.leaveTheGame(last);

            assertThat(coliseum.told(last)).startsWith(noClock(last));
            assertThat(heard).containsExactly("leaving " + last.getName());
        }

        /** Who comes back is in Giran. */
        @ParameterizedTest(name = "fighting: {0}")
        @ValueSource(booleans = {true, false})
        void whoLeaves_shouldHaveNoPlaceInTheArenaAnyMore(boolean fighting) {
            begin(fighting);

            coliseum.leaveTheGame(last);

            assertThat(coliseum.forgotten).endsWith(last);
        }

        @Test
        void whoLeavesAfterTheFight_shouldChangeNothing() {
            begin(true);
            pass(WITH_SIDES.fight());
            final Player winner = winner();
            coliseum.forgetWhatWasTold();

            coliseum.leaveTheGame(last);
            pass(Duration.ofSeconds(7));

            assertThat(coliseum.told(winner)).doesNotContain(withEffect(ScriptText.EVENT_ENEMY_GIVES_UP, 7));
            assertThat(coliseum.isRunning()).isFalse();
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

        @ParameterizedTest
        @EnumSource(
                value = Team.class,
                names = {"BLUE", "RED"})
        void side_shouldWinByItsPoints(Team side) {
            final List<Player> players = fight(WITH_SIDES, 6);
            final List<Player> winners = coliseum.playersOf(side, players);
            final List<Player> losers = coliseum.playersOf(ArenaMatch.enemyOf(side), players);
            final Player outside = winners.getLast();
            coliseum.die(losers.getFirst(), winners.getFirst());
            coliseum.reflections.put(outside, 0);
            coliseum.forgetWhatWasTold();

            pass(WITH_SIDES.fight());

            final Player winner = winners.getFirst();
            assertThat(coliseum.told(winner))
                    .filteredOn(shown -> !(shown instanceof ScreenLineShown))
                    .startsWith(
                            withEffect(side == Team.BLUE ? ScriptText.EVENT_BLUE_WINS : ScriptText.EVENT_RED_WINS, 7))
                    .contains(GestureShown.of(winner, 3))
                    .anyMatch(shown -> (shown instanceof SkillAnimationPlayed played) && (played.skillId() == 5_965));
            coliseum.assertPaid(winner, 1_000);
            coliseum.assertNotPaid(outside);
            losers.forEach(coliseum::assertNotPaid);
        }

        @Test
        void tie_shouldPayNobody() {
            final List<Player> players = fight(WITH_SIDES, 4);

            pass(WITH_SIDES.fight());

            assertThat(players).allSatisfy(player -> {
                assertThat(coliseum.told(player))
                        .contains(withEffect(ScriptText.EVENT_TIE, 7), GestureShown.of(player, 13));
                coliseum.assertNotPaid(player);
            });
        }

        @Test
        void end_shouldHoldEverybody_andLetTheDeadGetUpWhereTheyLie() {
            final List<Player> players = fight(WITH_SIDES, 4);
            final Summon summon = coliseum.summonOf(players.getFirst());
            final Player dead = players.getLast();
            pass(WITH_SIDES.fight().minusSeconds(5));
            coliseum.die(dead, null);
            clearInvocations(coliseum.movements);

            pass(Duration.ofSeconds(5));

            assertThat(coliseum.isDead(dead)).isFalse();
            verify(coliseum.movements, never()).teleportNear(any(), any(), anyInt());
            verify(coliseum.movements).hold(dead);
            verify(coliseum.movements).hold(summon);
            verify(coliseum.death).protect(summon);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.scripts.custom.events.ArenaEventsTest#bothKinds")
        void wayHome_shouldFollowTheLastScores(ArenaRules rules) {
            final List<Player> players = fight(rules, 4);
            final Player one = players.getFirst();
            final boolean alone = rules == ALONE;
            pass(rules.fight());
            coliseum.forgetWhatWasTold();

            pass(Duration.ofMillis(3_499));
            assertThat(coliseum.told(one)).isEmpty();
            pass(Duration.ofMillis(1));
            final MatchScoresShown board = scores(MatchPhase.OVER, "P1", 0, "P2", 0, "P3", 0, "P4", 0);
            assertThat(coliseum.told(one)).isEqualTo(alone ? List.of(board) : List.of(board, noClock(one)));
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

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.scripts.custom.events.ArenaEventsTest#bothKinds")
        void wayHome_shouldTakeThePlayersOneByOne_eachHeldAndProtectedUntilThen(ArenaRules rules) {
            final List<Player> players = fight(rules, 4);
            final Summon summon = coliseum.summonOf(players.getLast());
            pass(rules.fight());
            clearInvocations(coliseum.movements, coliseum.death);
            pass(Duration.ofMillis(6_999));
            // By this clock the time of every pass is spent at once.
            final long[] now = new long[1];
            final MassWork before =
                    WorldLoopExtension.callInPass(() -> MassWork.swap(new MassWork(() -> now[0] += 10_000_000)));
            try {
                pass(Duration.ofMillis(1));
                assertThat(coliseum.ejected).hasSizeLessThan(4);
                players.stream()
                        .filter(player -> !coliseum.ejected.contains(player))
                        .forEach(player -> {
                            verify(coliseum.movements, never()).release(player);
                            verify(coliseum.death, never()).unprotect(player);
                        });
                verify(coliseum.death, never()).unprotect(summon);

                IntStream.range(0, 10).forEach(_ -> pass(Duration.ofMillis(100)));
                assertThat(coliseum.ejected).isEqualTo(players);
                players.forEach(player -> {
                    verify(coliseum.movements).release(player);
                    verify(coliseum.death).unprotect(player);
                });
                verify(coliseum.movements).release(summon);
                verify(coliseum.death).unprotect(summon);
            } finally {
                WorldLoopExtension.runInPass(() -> MassWork.swap(before));
            }
        }

        @Test
        void deathAfterTheMatch_shouldBeLikeAnyOther() {
            final Player player = fight(WITH_SIDES, 4).getFirst();
            pass(WITH_SIDES.fight());
            pass(Duration.ofSeconds(7));
            heard.clear();

            coliseum.die(player, null);

            assertThat(heard).isEmpty();
            assertThat(coliseum.clicksAWayBack(player)).isFalse();
        }
    }

    @Nested
    class TwoMatchesAtOnce {
        private static final ArenaRules SECOND_GAME =
                WITH_SIDES.toBuilder().manager(MANAGER + 1).build();

        @Test
        void playersOfAnotherMatch_shouldBeLeftAlone() {
            open(WITH_SIDES, SECOND_GAME);
            coliseum.begin(0);
            coliseum.begin(1);
            final List<Player> first = coliseum.signUp(4, MANAGER);
            final List<Player> second = coliseum.signUp(4, MANAGER + 1);
            pass(WITH_SIDES.signUp());
            final Player enemy = blue(second).getFirst();
            coliseum.forgetWhatWasTold();
            clearInvocations(coliseum.movements);

            coliseum.enter(enemy, Coliseum.BASE_OF_RED);

            final ArgumentCaptor<Location> back = ArgumentCaptor.forClass(Location.class);
            verify(coliseum.movements).teleportNear(eq(enemy), back.capture(), eq(50));
            assertThat(back.getValue().getInstanceId()).isEqualTo(8);
            assertThat(coliseum.told(enemy)).hasSize(1);
            coliseum.exit(enemy, Coliseum.BASE_OF_RED);
            verify(coliseum.casting).end(enemy, new SkillHolder(100_000, 1));
            coliseum.die(enemy, first.getFirst());
            assertThat(heard).containsExactly("died " + enemy.getName() + " by null");
            coliseum.cancel();
            assertThat(first).noneMatch(coliseum::isOn);
            assertThat(second).allMatch(coliseum::isOn);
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
            open(WITH_SIDES);
            coliseum.begin();
            final List<Player> players = coliseum.signUp(4, MANAGER);

            coliseum.cancel();

            assertThat(coliseum.npcs(MANAGER)).isEmpty();
            assertThat(heard).isEmpty();
            assertEverybodyIsFree(players, WITH_SIDES);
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
            assertThat(coliseum.ejected).isEqualTo(players);
            assertEverybodyIsFree(players, ALONE);
        }

        @Test
        void cancel_shouldEndAFight_andThePartiesOfTheTeams() {
            final List<Player> players = fight(WITH_SIDES, 4);
            final Player one = players.getFirst();

            coliseum.cancel();

            assertThat(heard).endsWith("over");
            assertThat(coliseum.told(one)).startsWith(noClock(one)).hasSize(2);
            assertThat(players).extracting(Player::getParty).containsOnlyNulls();
            players.forEach(player -> {
                final InOrder order = inOrder(coliseum.death);
                order.verify(coliseum.death).protect(player);
                order.verify(coliseum.death).unprotect(player);
            });
            assertThat(coliseum.closing.values()).containsExactly(MINUTE);
            assertThat(coliseum.ejected).isEqualTo(players);
            assertEverybodyIsFree(players, WITH_SIDES);
        }

        @Test
        void nextMatch_shouldBeginFresh_afterOneThatWasCancelled() {
            final List<Player> players = fight(WITH_SIDES, 5);
            final List<Player> reds = red(players);
            coliseum.die(blue(players).getFirst(), reds.getFirst());
            reds.forEach(coliseum::leaveTheGame);
            coliseum.cancel();
            heard.clear();

            coliseum.begin();
            final List<Player> next = coliseum.signUp(4, MANAGER);
            pass(WITH_SIDES.signUp());
            pass(WITH_SIDES.gathering());
            final Player red = red(next).getFirst();
            final Player blue = blue(next).getFirst();
            coliseum.forgetWhatWasTold();
            coliseum.die(blue, red);

            assertThat(coliseum.told(red))
                    .contains(ScreenTextShown.builder(ScriptText.TEAM_SCORE, Duration.ofSeconds(15))
                            .number(0)
                            .number(1)
                            .position(ScreenLineShown.Position.BOTTOM_RIGHT)
                            .fade(true)
                            .build());
            pass(WITH_SIDES.fight());
            assertThat(coliseum.told(red)).contains(withEffect(ScriptText.EVENT_RED_WINS, 7));
        }
    }

    /** The world around the arena: players who sign up, die and come into a base, and what they are shown. Its time is that of the loop. */
    public static final class Coliseum implements AutoCloseable {
        public static final int BASE_OF_BLUE = 200_141;
        public static final int BASE_OF_RED = 200_142;

        public final Casting casting = mock(Casting.class);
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
        /** Who has no place in the arena any more, also when they come back into the game. */
        private final List<Player> forgotten = new ArrayList<>();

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
            arena = new ArenaEvents(casting, death, new Starts(), movements, made, spawns, speech, ScriptPlay.timers());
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
            doAnswer(call -> forgotten.add(call.getArgument(0))).when(world).forgetPlayer(any());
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
                    () -> zone(zoneId).getListeners(type).forEach(listener -> listener.executeEvent(event)));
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
