/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.EmptyDatapackExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.ArrivalProtection;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AttackableTest {
    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Test
    void isSpoiledFor_shouldNameTheSpoilerAndTheirParty() {
        final Player spoiler = mock(Player.class);
        final Player friend = mock(Player.class);
        final Player stranger = mock(Player.class);
        when(spoiler.getObjectId()).thenReturn(11);
        when(friend.getObjectId()).thenReturn(12);
        when(stranger.getObjectId()).thenReturn(13);
        when(friend.isInLooterParty(11)).thenReturn(true);
        final List<Boolean> actual = new ArrayList<>();

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = new TestAttackable();
            actual.add(monster.isSpoiledFor(spoiler));
            monster.setSpoilerObjectId(11);
            actual.add(monster.isSpoiledFor(spoiler));
            actual.add(monster.isSpoiledFor(friend));
            actual.add(monster.isSpoiledFor(stranger));
        });

        assertThat(actual).containsExactly(false, true, true, false);
    }

    @Nested
    @ResourceLock("GameSettings.RATES")
    class Harvest {
        /** Each of the skills 4303 to 4310 multiplies the crops, by 2 up to 9: together 362,880 of them. */
        @Test
        void setSeeded_shouldGiveTheCropsTimesTheManorRate_whenTheyAreMoreThanAnIntHolds() {
            final Seed seed = mock(Seed.class);
            when(seed.getLevel()).thenReturn(85);
            final Player seeder = mock(Player.class);
            final Map<Integer, Skill> multipliers = IntStream.rangeClosed(4_303, 4_310)
                    .boxed()
                    .collect(Collectors.toMap(Function.identity(), _ -> mock(Skill.class)));

            try (ChangedSetting<RatesSettings> _ = ChangedSetting.of(GameSettings.RATES, "manor=10000")) {
                final long actual = WorldLoopExtension.callInPass(() -> {
                    final TestAttackable monster = new TestAttackable();
                    monster.getTemplate().setSkills(multipliers);
                    monster.setSeeded(seed, seeder);
                    monster.setSeeded(seeder);
                    return monster.takeHarvest().getCount();
                });

                assertThat(actual).isEqualTo(3_628_800_000L);
            }
        }
    }

    @Nested
    class AggroLookups {
        @Test
        void getAggroInfo_shouldAnswerTheEntryOfTheAttacker() {
            final AtomicReference<AggroInfo> actual = new AtomicReference<>();
            final AtomicReference<Creature> expected = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                expected.set(new TestAttackable());
                attackable.addDamageHate(expected.get(), 10, 10);
                actual.set(attackable.getAggroInfo(expected.get()));
            });

            assertThat(WorldLoopExtension.callInPass(actual.get()::getAttacker)).isSameAs(expected.get());
        }

        /** The same character after a new login: equal, and another object. */
        @Test
        void addDamageHate_shouldNameTheAttackerThatIsBack_andKeepItsDamage() {
            WorldLoopExtension.runInPass(() -> {
                final Creature gone = new TestAttackable();
                final TestAttackable attackable = new TestAttackable();
                // The numbers begin anew, so the next object gets that of the first one.
                ids();
                final Creature back = new TestAttackable();
                assertThat(back).isEqualTo(gone).isNotSameAs(gone);
                attackable.addDamageHate(gone, 100, 70);

                attackable.addDamageHate(back, 10, 7);

                assertThat(attackable.getAggroList()).hasSize(1);
                assertThat(attackable.getAggroList().keySet())
                        .allSatisfy(attacker -> assertThat(attacker).isSameAs(back));
                final AggroInfo actual = attackable.getAggroInfo(back);
                assertThat(actual.getAttacker()).isSameAs(back);
                assertThat(actual.getDamage()).isEqualTo(110);
                assertThat(actual.getHate()).isEqualTo(7);
            });
        }

        @Test
        void addDamageHate_shouldCountALateBiteOfTheObjectThatHasLeft_forTheAttackerThatIsBack() {
            WorldLoopExtension.runInPass(() -> {
                final Creature gone = new TestAttackable();
                final TestAttackable attackable = new TestAttackable();
                ids();
                final Creature back = new TestAttackable();
                ReflectionTestUtils.setField(back, "spawned", true);
                attackable.addDamageHate(back, 10, 7);

                attackable.addDamageHate(gone, 5, 3);

                final AggroInfo actual = attackable.getAggroInfo(back);
                assertThat(actual.getAttacker()).isSameAs(back);
                assertThat(actual.getDamage()).isEqualTo(15);
            });
        }

        @Test
        void getAggroInfo_shouldAnswerNull_whenTheCreatureIsNoAttacker() {
            final AtomicReference<AggroInfo> actual = new AtomicReference<>(mock(AggroInfo.class));

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addDamageHate(new TestAttackable(), 10, 10);
                actual.set(attackable.getAggroInfo(new TestAttackable()));
            });

            assertThat(actual.get()).isNull();
        }

        @Test
        void isAggroListEmpty_shouldFollowTheList() {
            final List<Boolean> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                actual.add(attackable.isAggroListEmpty());
                attackable.addDamageHate(new TestAttackable(), 10, 10);
                actual.add(attackable.isAggroListEmpty());
                attackable.clearAggroList();
                actual.add(attackable.isAggroListEmpty());
            });

            assertThat(actual).containsExactly(true, false, true);
        }

        @Test
        void getAggroList_shouldKeepTheOrderTheAttackersCameIn() {
            final List<Creature> expected = new ArrayList<>();
            final List<Creature> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                for (int i = 0; i < 5; i++) {
                    expected.add(new TestAttackable());
                }
                expected.forEach(attacker -> attackable.addDamageHate(attacker, 10, 10));
                actual.addAll(attackable.getAggroList().keySet());
            });

            assertThat(actual).containsExactlyElementsOf(expected);
        }
    }

    @Nested
    class Orders {
        private final List<Boolean> actual = new ArrayList<>();

        /** @param change what happens to the NPC and its target, which it hates again afterwards */
        private void order(BiConsumer<TestAttackable, TestAttackable> change) {
            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final TestAttackable target = new TestAttackable();
                target.setSpawned(true);
                attackable.attackByOrder(target, 10);
                actual.add(attackable.isOrderedAt(target));
                change.accept(attackable, target);
                attackable.addDamageHate(target, 0, 10);
                actual.add(attackable.isOrderedAt(target));
            });
        }

        @Test
        void order_shouldLast_whileTheTargetIsHated() {
            order((attackable, target) -> attackable.addDamageHate(new TestAttackable(), 10, 1_000));

            assertThat(actual).containsExactly(true, true);
        }

        @Test
        void order_shouldEnd_withTheHate() {
            order(TestAttackable::stopHating);

            assertThat(actual).containsExactly(true, false);
        }

        /** So it does at a new spawn, when it gives up, and when it leaves the instance. */
        @Test
        void order_shouldEnd_whenEverybodyIsForgotten() {
            order((attackable, target) -> attackable.clearAggroList());

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void order_shouldEnd_whenTheTargetHasGone() {
            order((attackable, target) -> {
                target.setSpawned(false);
                attackable.getMostHated();
                target.setSpawned(true);
            });

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void order_shouldEnd_withTheNextOne() {
            order((attackable, target) -> attackable.attackByOrder(new TestAttackable(), 10));

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void order_shouldNotHold_whenTheTargetIsInAnotherInstance() {
            order((attackable, target) ->
                    ((Location) ReflectionTestUtils.getField(target, "location")).setInstanceId(7));

            assertThat(actual).containsExactly(true, false);
        }
    }

    @Nested
    class Hates {
        @Test
        void hates_shouldKeepTheDamageOfWhoCannotBeAttackedNow() {
            final List<Object> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final TestAttackable attacker = new TestAttackable();
                attackable.addDamageHate(attacker, 90, 10);
                attacker.setSpawned(true);
                actual.add(attackable.hates(attacker));
                attacker.setInvisible(true);
                actual.add(attackable.hates(attacker));
                actual.add(attackable.getAggroInfo(attacker).getDamage());
            });

            assertThat(actual).containsExactly(true, false, 90L);
        }

        @Test
        void hates_shouldBeFalse_whenTheAttackerIsForgottenOrUnknown() {
            final List<Boolean> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final TestAttackable attacker = new TestAttackable();
                attacker.setSpawned(true);
                actual.add(attackable.hates(attacker));
                attackable.addDamageHate(attacker, 90, 10);
                attackable.getAggroInfo(attacker).stopHate();
                actual.add(attackable.hates(attacker));
            });

            assertThat(actual).containsExactly(false, false);
        }
    }

    @Nested
    class GetHating {
        @ParameterizedTest(name = "{0}")
        @MethodSource("whoCannotBeAttackedNow")
        void getHating_shouldForgetTheHate_andKeepTheDamage(Consumer<Player> becomes) {
            final Player attacker = WorldTestObjects.player(0x7ffe_0201);
            when(attacker.isSpawned()).thenReturn(true);
            final WorldRegion region = WorldLoopExtension.callInPass(AttackableTest::region);
            when(attacker.getWorldRegion()).thenReturn(region);

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable monster = spawnedIn(region, new TestAttackable());
                monster.addDamageHate(attacker, 90, 10);
                assertThat(monster.getMostHated()).isSameAs(attacker);

                becomes.accept(attacker);

                assertThat(monster.getHating(attacker)).isZero();
                assertThat(monster.getMostHated()).isNull();
                assertThat(monster.isInAggroList(attacker)).isTrue();
                assertThat(monster.getAggroInfo(attacker).getDamage()).isEqualTo(90);
            });
        }

        static Stream<Named<Consumer<Player>>> whoCannotBeAttackedNow() {
            return Stream.of(
                    Named.of("invulnerable", player -> when(player.isInvul()).thenReturn(true)),
                    Named.of("invisible", player -> when(player.isInvisible()).thenReturn(true)),
                    Named.of(
                            "on its way by teleport",
                            player -> when(player.isSpawned()).thenReturn(false)),
                    Named.of("just arrived", ArrivalProtection.SPAWN::begin),
                    Named.of("dead", player -> when(player.isAlikeDead()).thenReturn(true)));
        }
    }

    @Nested
    class StopHatingEverybody {
        @Test
        void stopHatingEverybody_shouldKeepWhatEachHasDealt() {
            WorldLoopExtension.runInPass(() -> {
                final WorldRegion region = region();
                final TestAttackable monster = spawnedIn(region, new TestAttackable());
                final TestAttackable first = spawnedIn(region, new TestAttackable());
                final TestAttackable second = spawnedIn(region, new TestAttackable());
                monster.addDamageHate(first, 90, 10);
                monster.addDamageHate(second, 30, 20);

                monster.stopHatingEverybody();

                assertThat(monster.getMostHated()).isNull();
                assertThat(monster.getAggroInfo(first).getDamage()).isEqualTo(90);
                assertThat(monster.getAggroInfo(second).getDamage()).isEqualTo(30);
            });
        }

        /** The skill of the only one it hates may not take the share of those it cannot hate now. */
        @Test
        void reduceHate_shouldKeepWhatEachHasDealt_whenNobodyIsHatedAnyMore() {
            WorldLoopExtension.runInPass(() -> {
                final WorldRegion region = region();
                final TestAttackable monster = spawnedIn(region, new TestAttackable());
                final TestAttackable spared = spawnedIn(region, new TestAttackable());
                final TestAttackable hated = spawnedIn(region, new TestAttackable());
                monster.addDamageHate(spared, 90, 10);
                monster.stopHating(spared);
                monster.addDamageHate(hated, 30, 20);

                monster.reduceHate(hated, -20);

                assertThat(monster.getMostHated()).isNull();
                assertThat(monster.getAggroInfo(spared).getDamage()).isEqualTo(90);
                assertThat(monster.getAggroInfo(hated).getDamage()).isEqualTo(30);
            });
        }
    }

    @Nested
    class ForgetHealedWounds {
        @ParameterizedTest(name = "life: {0} of 100, hate: {1}, forgets: {2}")
        @CsvSource({"100, 0, true", "99, 0, false", "100, 5, false"})
        void forgetHealedWounds_shouldLeaveNobodyAShare_whenItIsHealedAndHatesNobody(
                double life, long hate, boolean forgets) {
            WorldLoopExtension.runInPass(() -> {
                final WorldRegion region = region();
                final TestAttackable monster = spawnedIn(region, new Wounded(life));
                final TestAttackable attacker = spawnedIn(region, new TestAttackable());
                monster.addDamageHate(attacker, 90, 10);
                monster.stopHating(attacker);
                monster.getAggroInfo(attacker).addHate(hate);

                monster.forgetHealedWounds();

                assertThat(monster.isInAggroList(attacker)).isEqualTo(!forgets);
            });
        }

        private static final class Wounded extends TestAttackable {
            private final double life;

            private Wounded(double life) {
                this.life = life;
            }

            @Override
            public double getCurrentHp() {
                return life;
            }

            @Override
            public int getMaxHp() {
                return 100;
            }
        }
    }

    @Nested
    @ExtendWith(EmptyDatapackExtension.class)
    class OnSpawn {
        @ParameterizedTest(name = "a player in the next region: {0}")
        @ValueSource(booleans = {true, false})
        void onSpawn_shouldLetItThink_whenAPlayerSeesItFromTheNextRegion(boolean playerIsNear) {
            final CreatureAI ai = mock(CreatureAI.class);

            try (MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class);
                    MockedStatic<EventDispatcher> events = mockStatic(EventDispatcher.class)) {
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                events.when(EventDispatcher::getInstance).thenReturn(mock(EventDispatcher.class));
                WorldLoopExtension.runInPass(() -> {
                    final WorldRegion region = region();
                    if (playerIsNear) {
                        region.incrementActiveNeighbors();
                    }
                    final TestAttackable attackable = spawnedIn(region, new TestAttackable());
                    ReflectionTestUtils.setField(attackable, "ai", ai);
                    attackable.onSpawn();
                });
            }

            verify(ai, times(playerIsNear ? 0 : 1)).stopAITask();
        }

        /** Or whoever draws a raid boss over its leash takes the share of all. */
        @ParameterizedTest(name = "by a teleport: {0}")
        @ValueSource(booleans = {true, false})
        void anotherPlace_shouldEndTheHate_andTheShareOnlyWhenItIsNoTeleport(boolean teleport) {
            try (MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class);
                    MockedStatic<EventDispatcher> events = mockStatic(EventDispatcher.class)) {
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                events.when(EventDispatcher::getInstance).thenReturn(mock(EventDispatcher.class));
                WorldLoopExtension.runInPass(() -> {
                    final WorldRegion region = region();
                    final TestAttackable monster = spawnedIn(region, new TestAttackable());
                    ReflectionTestUtils.setField(monster, "ai", mock(CreatureAI.class));
                    final TestAttackable attacker = spawnedIn(region, new TestAttackable());
                    monster.addDamageHate(attacker, 90, 10);

                    monster.setTeleporting(teleport);
                    monster.decayMe();
                    spawnedIn(region, monster).onSpawn();

                    assertThat(monster.getMostHated()).isNull();
                    assertThat(monster.isInAggroList(attacker)).isEqualTo(teleport);
                    if (teleport) {
                        assertThat(monster.getAggroInfo(attacker).getDamage()).isEqualTo(90);
                    }
                });
            }
        }
    }

    /** Through the whole way, with its own AI and a new home far from where it stands. */
    @Nested
    class TeleToLocation {
        @ParameterizedTest(name = "a player is near: {0}")
        @ValueSource(booleans = {true, false})
        void teleToLocation_shouldKeepTheDamage_whoeverSeesIt(boolean seen) {
            final Spawn home = mock(Spawn.class);
            when(home.getX()).thenReturn(5_000);
            when(home.getLocation()).thenReturn(new Location(5_000, 0, 0));

            try (MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class);
                    MockedStatic<EventDispatcher> events = mockStatic(EventDispatcher.class);
                    MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class)) {
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                events.when(EventDispatcher::getInstance).thenReturn(mock(EventDispatcher.class));
                final ZoneManager manager = mock(ZoneManager.class);
                when(manager.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
                zones.when(ZoneManager::getInstance).thenReturn(manager);
                WorldLoopExtension.runInPass(() -> {
                    final WorldRegion region = region();
                    if (seen) {
                        region.incrementActiveNeighbors();
                    }
                    final TestAttackable monster = spawnedIn(region, new TestAttackable());
                    final TestAttackable attacker = spawnedIn(region, new TestAttackable());
                    monster.addDamageHate(attacker, 90, 10);
                    ReflectionTestUtils.setField(monster.getAI(), "intention", Intention.ATTACK);
                    monster.stopHatingEverybody();
                    monster.setSpawn(home);
                    assertThat(monster.getAggroInfo(attacker).getDamage()).isEqualTo(90);

                    try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                        geo.when(() -> Geo.reachable(
                                        anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                                .thenReturn(new Location(5_000, 0, 0));
                        monster.teleToLocation(5_000, 0, 0, 0, 0, 0);
                    }

                    assertThat(monster.isTeleporting()).isFalse();
                    assertThat(monster.getAggroInfo(attacker).getDamage()).isEqualTo(90);
                });
            }
        }
    }

    @Nested
    class GetMostHated {
        @Test
        void getMostHated_shouldAnswerTheFirstAttacker_whenTwoHateEqually() {
            final List<Creature> actual = new ArrayList<>();
            final AtomicReference<Creature> expected = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final WorldRegion region = region();
                final TestAttackable attackable = spawnedIn(region, new TestAttackable());
                expected.set(spawnedIn(region, new TestAttackable()));
                attackable.addDamageHate(expected.get(), 10, 50);
                attackable.addDamageHate(spawnedIn(region, new TestAttackable()), 10, 50);
                actual.add(attackable.getMostHated());
                actual.add(attackable.getMostHated());
            });

            assertThat(actual).containsExactly(expected.get(), expected.get());
        }
    }

    @Nested
    class CollectAttackers {
        @Test
        void collectAttackers_shouldAppendTheAcceptedAttackersInListOrder() {
            final List<Creature> expected = new ArrayList<>();
            final List<Creature> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final Creature present = new TestAttackable();
                actual.add(present);
                expected.add(present);
                final List<Creature> attackers = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    attackers.add(new TestAttackable());
                }
                attackers.forEach(attacker -> attackable.addDamageHate(attacker, 10, 10));
                expected.add(attackers.get(1));
                expected.add(attackers.get(3));
                attackable.collectAttackers(attacker -> (attackers.indexOf(attacker) % 2) == 1, actual);
            });

            assertThat(actual).containsExactlyElementsOf(expected);
        }

        @Test
        void collectAttackers_shouldTestEveryAttacker_whenTheFilterClearsTheList() {
            final List<Creature> expected = new ArrayList<>();
            final List<Creature> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                for (int i = 0; i < 3; i++) {
                    expected.add(new TestAttackable());
                }
                expected.forEach(attacker -> attackable.addDamageHate(attacker, 10, 10));
                attackable.collectAttackers(
                        attacker -> {
                            attackable.clearAggroList();
                            return true;
                        },
                        actual);
            });

            assertThat(actual).containsExactlyElementsOf(expected);
        }
    }

    @Nested
    class GetMostHatedAttacker {
        @Test
        void getMostHatedAttacker_shouldAnswerTheAcceptedAttackerWithTheMostHate() {
            final AtomicReference<Creature> actual = new AtomicReference<>();
            final AtomicReference<Creature> expected = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final Creature rejected = new TestAttackable();
                expected.set(new TestAttackable());
                attackable.addDamageHate(new TestAttackable(), 10, 10);
                attackable.addDamageHate(rejected, 10, 90);
                attackable.addDamageHate(expected.get(), 10, 50);
                actual.set(attackable.getMostHatedAttacker(attacker -> attacker != rejected));
            });

            assertThat(actual.get()).isSameAs(expected.get());
        }

        @Test
        void getMostHatedAttacker_shouldAnswerTheFirstAttacker_whenTwoHateEqually() {
            final AtomicReference<Creature> actual = new AtomicReference<>();
            final AtomicReference<Creature> expected = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                expected.set(new TestAttackable());
                attackable.addDamageHate(expected.get(), 10, 50);
                attackable.addDamageHate(new TestAttackable(), 10, 50);
                actual.set(attackable.getMostHatedAttacker(attacker -> true));
            });

            assertThat(actual.get()).isSameAs(expected.get());
        }

        @Test
        void getMostHatedAttacker_shouldAnswerTheAttacker_whenItsHateIsNegative() {
            final AtomicReference<Creature> actual = new AtomicReference<>();
            final AtomicReference<Creature> expected = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                expected.set(new TestAttackable());
                attackable.addDamageHate(expected.get(), 10, -5);
                actual.set(attackable.getMostHatedAttacker(attacker -> true));
            });

            assertThat(actual.get()).isSameAs(expected.get());
        }

        @Test
        void getMostHatedAttacker_shouldAnswerNull_whenTheFilterAcceptsNone() {
            final AtomicReference<Creature> actual = new AtomicReference<>(mock(Creature.class));

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addDamageHate(new TestAttackable(), 10, 10);
                actual.set(attackable.getMostHatedAttacker(attacker -> false));
            });

            assertThat(actual.get()).isNull();
        }
    }

    @Nested
    class AddHateToAttackers {
        @Test
        void addHateToAttackers_shouldAddTheHateToEveryAttackerAndNoDamage() {
            final List<Long> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final Creature first = new TestAttackable();
                final Creature second = new TestAttackable();
                attackable.addDamageHate(first, 10, 10);
                attackable.addDamageHate(second, 10, 30);
                attackable.addHateToAttackers(-5);
                actual.add(attackable.getAggroInfo(first).getHate());
                actual.add(attackable.getAggroInfo(second).getHate());
                actual.add(attackable.getAggroInfo(first).getDamage());
            });

            assertThat(actual).containsExactly(5L, 25L, 10L);
        }
    }

    @Nested
    class AddAggroFrom {
        @Test
        void addAggroFrom_shouldAddEveryAttackerOfTheSource() {
            final AtomicReference<Set<Creature>> actual = new AtomicReference<>();
            final List<Creature> expected = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable source = new TestAttackable();
                final TestAttackable minion = new TestAttackable();
                expected.add(new TestAttackable());
                expected.add(new TestAttackable());
                expected.forEach(attacker -> source.addDamageHate(attacker, 10, 10));
                minion.addAggroFrom(source);
                actual.set(Set.copyOf(minion.getAggroList().keySet()));
            });

            assertThat(actual.get()).containsExactlyInAnyOrderElementsOf(expected);
        }

        @Test
        void addAggroFrom_shouldChangeNothing_whenTheSourceIsItself() {
            final List<Long> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final TestAttackable attacker = new TestAttackable();
                attackable.addDamageHate(attacker, 10, 25);
                attackable.addAggroFrom(attackable);
                actual.add(attackable.getAggroInfo(attacker).getHate());
                actual.add(attackable.getAggroInfo(attacker).getDamage());
            });

            assertThat(actual).containsExactly(25L, 10L);
        }

        @Test
        void addAggroFrom_shouldGiveTheMinionItsOwnEntryWithTheHateOfTheSourceAndNoDamage() {
            final AtomicReference<AggroInfo> actual = new AtomicReference<>();
            final AtomicReference<AggroInfo> source = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable master = new TestAttackable();
                final TestAttackable minion = new TestAttackable();
                final TestAttackable attacker = new TestAttackable();
                master.addDamageHate(attacker, 10, 25);
                minion.addAggroFrom(master);
                source.set(master.getAggroInfo(attacker));
                actual.set(minion.getAggroInfo(attacker));
            });

            assertThat(actual.get()).isNotSameAs(source.get());
            assertThat(WorldLoopExtension.callInPass(actual.get()::getHate)).isEqualTo(25);
            assertThat(WorldLoopExtension.callInPass(actual.get()::getDamage)).isZero();
        }

        @Test
        void addAggroFrom_shouldKeepTheSourceEntry_whenTheMinionIsDamagedLater() {
            final AtomicReference<AggroInfo> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable master = new TestAttackable();
                final TestAttackable minion = new TestAttackable();
                final TestAttackable attacker = new TestAttackable();
                master.addDamageHate(attacker, 10, 25);
                minion.addAggroFrom(master);
                minion.addDamageHate(attacker, 500, 500);
                actual.set(master.getAggroInfo(attacker));
            });

            assertThat(WorldLoopExtension.callInPass(actual.get()::getDamage)).isEqualTo(10);
            assertThat(WorldLoopExtension.callInPass(actual.get()::getHate)).isEqualTo(25);
        }
    }

    @Nested
    class CollectionGetters {
        @ParameterizedTest(name = "{0}")
        @MethodSource("writesThroughGetters")
        void collectionGetter_shouldRefuseWrites(Consumer<Attackable> write) {
            final AtomicReference<Throwable> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addDamageHate(new TestAttackable(), 10, 10);
                actual.set(catchThrowable(() -> write.accept(attackable)));
            });

            assertThat(actual.get()).isInstanceOf(UnsupportedOperationException.class);
        }

        static Stream<Named<Consumer<Attackable>>> writesThroughGetters() {
            return Stream.of(
                    Named.of(
                            "getAggroList",
                            attackable -> attackable.getAggroList().clear()),
                    Named.of(
                            "getAggroList values",
                            attackable -> attackable.getAggroList().values().clear()));
        }

        @Test
        void getAggroList_shouldVisitEveryAttacker_whenTheListIsClearedWhileIterating() {
            final List<Creature> expected = new ArrayList<>();
            final List<Creature> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                for (int i = 0; i < 3; i++) {
                    expected.add(new TestAttackable());
                }
                expected.forEach(attacker -> attackable.addDamageHate(attacker, 10, 10));
                for (Creature attacker : attackable.getAggroList().keySet()) {
                    actual.add(attacker);
                    attackable.clearAggroList();
                }
            });

            assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    private static WorldRegion region() {
        final WorldRegion region = new WorldRegion(0, 0, 0);
        region.setSurroundingRegions(new WorldRegion[] {region});
        return region;
    }

    private static <T extends Creature> T spawnedIn(WorldRegion region, T creature) {
        creature.setSpawned(true);
        creature.setWorldRegion(region);
        return creature;
    }
}
