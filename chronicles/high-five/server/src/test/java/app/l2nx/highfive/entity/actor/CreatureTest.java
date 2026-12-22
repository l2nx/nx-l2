/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.cache.RelationCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature.MoveData;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSkillUse;
import app.l2nx.highfive.mechanics.events.listeners.FunctionEventListener;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.movement.TeleportStarted;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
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
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CreatureTest {
    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Creature> call) {
            final Creature creature = attackableOnTheLoop();

            assertThatThrownBy(() -> call.accept(creature)).isInstanceOf(IllegalStateException.class);
        }

        static Stream<Named<Consumer<Creature>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("isInsideZone", creature -> creature.isInsideZone(ZoneId.PEACE)),
                    Named.of("getTeam", Creature::getTeam),
                    Named.of(
                            "addAttackerToAttackByList",
                            creature -> creature.addAttackerToAttackByList(attackableOnTheLoop())),
                    Named.of("addAttackerToAttackByList(null)", creature -> creature.addAttackerToAttackByList(null)));
        }

        @Test
        void getTeam_shouldAnswer_whenCalledOnTheLoop() {
            final Creature creature = attackableOnTheLoop();
            final AtomicReference<Object> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> actual.set(creature.getTeam()));

            assertThat(actual.get()).isNotNull();
        }
    }

    @Nested
    class IsChannelized {
        @ParameterizedTest(name = "channelizers {0}")
        @ValueSource(ints = {0, 1})
        void isChannelized_shouldReportAChannelizer_whenOneChannelsTheCreature(int channelizers) {
            final AtomicBoolean actual = new AtomicBoolean();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable channelized = new TestAttackable();
                channelized.getSkillChannelized();
                if (channelizers > 0) {
                    channelized.getSkillChannelized().addChannelizer(1_000, new TestAttackable());
                }
                actual.set(channelized.isChannelized());
            });

            assertThat(actual.get()).isEqualTo(channelizers > 0);
        }
    }

    @Nested
    class AttackByList {
        @Test
        void addAttackerToAttackByList_shouldKeepOneEntry_whenTheAttackerIsAddedTwice() {
            final AtomicReference<Set<Creature>> actual = new AtomicReference<>();
            final AtomicReference<Creature> expected = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                expected.set(new TestAttackable());
                attackable.addAttackerToAttackByList(expected.get());
                attackable.addAttackerToAttackByList(expected.get());
                actual.set(Set.copyOf(attackable.getAttackByList()));
            });

            assertThat(actual.get()).containsExactly(expected.get());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("ignoredAttackers")
        void addAttackerToAttackByList_shouldIgnoreTheAttacker_whenItIsNoOtherCreature(
                UnaryOperator<Creature> attackerOf) {
            final AtomicBoolean actual = new AtomicBoolean();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addAttackerToAttackByList(attackerOf.apply(attackable));
                actual.set(attackable.isAttackByListEmpty());
            });

            assertThat(actual.get()).isTrue();
        }

        static Stream<Named<UnaryOperator<Creature>>> ignoredAttackers() {
            return Stream.of(Named.of("null", attackable -> null), Named.of("itself", attackable -> attackable));
        }

        @Test
        void clearAttackByList_shouldEmptyTheList() {
            final AtomicReference<Set<Creature>> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addAttackerToAttackByList(new TestAttackable());
                attackable.clearAttackByList();
                actual.set(Set.copyOf(attackable.getAttackByList()));
            });

            assertThat(actual.get()).isEmpty();
        }

        @Test
        void isAttackedBy_shouldAnswerTrue_whenTheCreatureIsInTheList() {
            final AtomicBoolean actual = new AtomicBoolean();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                final TestAttackable attacker = new TestAttackable();
                attackable.addAttackerToAttackByList(attacker);
                actual.set(attackable.isAttackedBy(attacker));
            });

            assertThat(actual.get()).isTrue();
        }

        @Test
        void isAttackedBy_shouldAnswerFalse_whenTheCreatureIsNotInTheList() {
            final AtomicBoolean actual = new AtomicBoolean(true);

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addAttackerToAttackByList(new TestAttackable());
                actual.set(attackable.isAttackedBy(new TestAttackable()));
            });

            assertThat(actual.get()).isFalse();
        }

        @Test
        void isAttackByListEmpty_shouldFollowTheList() {
            final List<Boolean> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                actual.add(attackable.isAttackByListEmpty());
                attackable.addAttackerToAttackByList(new TestAttackable());
                actual.add(attackable.isAttackByListEmpty());
            });

            assertThat(actual).containsExactly(true, false);
        }
    }

    @Nested
    class FakePlayerDrops {
        @Test
        void getLastFakePlayerDrop_shouldAnswerTheLatestDrop() {
            final Item first = mock(Item.class);
            final Item expected = mock(Item.class);
            final AtomicReference<Item> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addFakePlayerDrop(first);
                attackable.addFakePlayerDrop(expected);
                actual.set(attackable.getLastFakePlayerDrop());
            });

            assertThat(actual.get()).isSameAs(expected);
        }

        @Test
        void getLastFakePlayerDrop_shouldAnswerNull_whenThereAreNoDrops() {
            final AtomicReference<Item> actual = new AtomicReference<>(mock(Item.class));

            WorldLoopExtension.runInPass(() -> actual.set(new TestAttackable().getLastFakePlayerDrop()));

            assertThat(actual.get()).isNull();
        }

        @Test
        void removeLastFakePlayerDrop_shouldRemoveTheLatestDrop() {
            final Item expected = mock(Item.class);
            final Item second = mock(Item.class);
            final AtomicReference<Item> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addFakePlayerDrop(expected);
                attackable.addFakePlayerDrop(second);
                attackable.removeLastFakePlayerDrop();
                actual.set(attackable.getLastFakePlayerDrop());
            });

            assertThat(actual.get()).isSameAs(expected);
        }

        @Test
        void clearFakePlayerDrops_shouldEmptyTheDrops() {
            final AtomicReference<Item> actual = new AtomicReference<>(mock(Item.class));

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addFakePlayerDrop(mock(Item.class));
                attackable.clearFakePlayerDrops();
                actual.set(attackable.getLastFakePlayerDrop());
            });

            assertThat(actual.get()).isNull();
        }
    }

    @Nested
    class UpdatePosition {
        private static final Duration STEP = Duration.ofMillis(50);

        private Creature movingTo(int x, int z) {
            final AtomicReference<Creature> creature = new AtomicReference<>();
            WorldLoopExtension.runInPass(() -> {
                final TestAttackable moving = new TestAttackable() {
                    @Override
                    public boolean isInsideZone(ZoneId zone) {
                        return false;
                    }
                };
                final CreatureStat stat = mock(CreatureStat.class);
                when(stat.getMoveSpeed()).thenReturn(100d);
                moving.setStat(stat);
                moving.setLocation(new Location(0, 0, 0)); // setXYZ refuses the origin.
                moving.setSpawned(true);
                final MoveData move = new MoveData();
                move.moveStartTime = ClockBridge.gameMillis();
                move.xDestination = x;
                move.zDestination = z;
                moving.move = move;
                creature.set(moving);
            });
            return creature.get();
        }

        @Test
        void updatePosition_shouldMoveOnEveryStepOfTheCadence(ManualGameClock clock) {
            final Creature creature = movingTo(200, 0);
            final List<Integer> actual = new ArrayList<>();

            for (int step = 0; step < 4; step++) {
                clock.advance(STEP);
                WorldLoopExtension.runInPass(() -> {
                    creature.updatePosition();
                    actual.add(creature.getX());
                });
            }

            assertThat(actual)
                    .zipSatisfy(
                            List.of(5, 10, 15, 20),
                            (x, expected) -> assertThat(x).isCloseTo(expected, within(1)));
        }

        @Test
        void updatePosition_shouldKeepTheFractionOfTheHeight_whenTheSlopeIsGentle(ManualGameClock clock) {
            final Creature creature = movingTo(200, -10);
            final AtomicReference<Integer> actual = new AtomicReference<>();

            for (int step = 0; step < 20; step++) {
                clock.advance(STEP);
                WorldLoopExtension.runInPass(() -> {
                    creature.updatePosition();
                    actual.set(creature.getZ());
                });
            }

            assertThat(actual.get()).isEqualTo(-5);
        }
    }

    @Nested
    class PendingState {
        private final List<String> sent = new ArrayList<>();

        private Creature recording() {
            final Player attacker = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(attacker.getPort()).thenReturn(port);
            doAnswer(call -> sent.add(nameOf(call.<Broadcast>getArgument(0).event())))
                    .when(port)
                    .emitShared(any());
            return WorldLoopExtension.callInPass(() -> {
                final Creature creature = new TestAttackable() {
                    @Override
                    public boolean needHpUpdate() {
                        return true;
                    }

                    @Override
                    public void forEachViewerPort(Consumer<ClientPort> send) {
                        send.accept(port);
                    }
                };
                creature.addStatusListener(attacker);
                return creature;
            });
        }

        private static String nameOf(ViewEvent event) {
            return event instanceof DeathShown || event instanceof Revived
                    ? event.getClass().getSimpleName()
                    : "state";
        }

        @Test
        void die_shouldComeAfterTheStateThatWaits() {
            final Creature creature = recording();
            WorldLoopExtension.runInPass(() -> {
                creature.setSpawned(true);
                Replication.markChanged(creature, StateChange.STATUS);
            });
            sent.clear();

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(creature, StateChange.STATUS);
                creature.getAI().notifyActionDeath();
            });

            assertThat(sent).startsWith("state", "DeathShown").containsOnlyOnce("state");
        }

        @Test
        void revive_shouldComeAfterTheStateThatWaits() {
            final Creature creature = recording();
            WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.STATUS));
            sent.clear();

            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(WorldObject.class))).thenReturn(mock(ZoneRegion.class));
            try (MockedStatic<ZoneManager> manager = mockStatic(ZoneManager.class)) {
                manager.when(ZoneManager::getInstance).thenReturn(zones);
                WorldLoopExtension.runInPass(() -> {
                    creature.setDead(true);
                    Replication.markChanged(creature, StateChange.STATUS);
                    creature.doRevive();
                });
            }

            assertThat(sent).startsWith("state", "Revived").containsOnlyOnce("state");
        }
    }

    @Nested
    class Regeneration {
        @Test
        void regeneration_shouldRunOnlyInTheWorld_whenTheCreatureIsWounded() {
            final List<Integer> timers = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TimerQueue queue = WorldPartition.loop().timers(TimeBase.GAME);
                final TestAttackable npc = new TestAttackable();
                final int before = queue.size();
                npc.setCurrentHp(1);
                timers.add(queue.size() - before);

                npc.setSpawned(true);
                npc.getStatus().resumeRegeneration();
                timers.add(queue.size() - before);

                npc.decayMe();
                timers.add(queue.size() - before);
                npc.setCurrentHp(2);
                timers.add(queue.size() - before);
            });

            assertThat(timers)
                    .as("before the spawn, in the world, after the exit, hurt after the exit")
                    .containsExactly(0, 1, 0, 0);
        }
    }

    @Nested
    class KnownRelations {
        @Test
        void putKnownRelation_shouldReplaceTheRelationOfTheObject() {
            final RelationCache expected = new RelationCache(2, true);
            final AtomicReference<RelationCache> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.putKnownRelation(7, new RelationCache(1, false));
                attackable.putKnownRelation(7, expected);
                actual.set(attackable.getKnownRelation(7));
            });

            assertThat(actual.get()).isSameAs(expected);
        }

        @Test
        void removeKnownRelation_shouldForgetOnlyThatObject() {
            final RelationCache kept = new RelationCache(1, false);
            final List<RelationCache> expected = Arrays.asList(null, kept);
            final List<RelationCache> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.putKnownRelation(7, new RelationCache(1, false));
                attackable.putKnownRelation(8, kept);
                attackable.removeKnownRelation(7);
                actual.add(attackable.getKnownRelation(7));
                actual.add(attackable.getKnownRelation(8));
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void getKnownRelation_shouldAnswerTheRelationOfTheObject() {
            final RelationCache expected = new RelationCache(2, true);
            final AtomicReference<RelationCache> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.putKnownRelation(7, expected);
                actual.set(attackable.getKnownRelation(7));
            });

            assertThat(actual.get()).isSameAs(expected);
        }

        @Test
        void getKnownRelation_shouldAnswerNull_whenTheObjectIsUnknown() {
            final AtomicReference<RelationCache> actual = new AtomicReference<>(new RelationCache(1, false));

            WorldLoopExtension.runInPass(() -> actual.set(new TestAttackable().getKnownRelation(7)));

            assertThat(actual.get()).isNull();
        }
    }

    @Nested
    class CollectionGetters {
        @ParameterizedTest(name = "{0}")
        @MethodSource("writesThroughGetters")
        void collectionGetter_shouldRefuseWrites(Consumer<Creature> write) {
            final AtomicReference<Throwable> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> actual.set(catchThrowable(() -> write.accept(new TestAttackable()))));

            assertThat(actual.get()).isInstanceOf(UnsupportedOperationException.class);
        }

        static Stream<Named<Consumer<Creature>>> writesThroughGetters() {
            return Stream.of(
                    Named.of(
                            "getAttackByList",
                            creature -> creature.getAttackByList().clear()),
                    Named.of("getSkills", creature -> creature.getSkills().clear()),
                    Named.of("getAllSkills", creature -> creature.getAllSkills().clear()),
                    Named.of(
                            "getSkillReuseTimeStamps",
                            creature -> creature.getSkillReuseTimeStamps().clear()),
                    Named.of(
                            "getItemReuseTimeStamps",
                            creature -> creature.getItemReuseTimeStamps().clear()));
        }

        @Test
        void getSkills_shouldVisitEverySkill_whenSkillsAreRemovedWhileIterating() {
            final Skill first = skill(1);
            final Skill second = skill(2);
            final List<Skill> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.addSkill(first);
                attackable.addSkill(second);
                for (Skill skill : attackable.getSkills().values()) {
                    actual.add(skill);
                    attackable.removeSkill(skill.getId());
                }
            });

            assertThat(actual).containsExactlyInAnyOrder(first, second);
        }

        private static Skill skill(int id) {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(id);
            return skill;
        }
    }

    @Nested
    class Title {
        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void setTitle_shouldHoldNoTitle_whenTheValueIsBlank(String value) {
            final AtomicReference<String> actual = new AtomicReference<>("unset");

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.setTitle("Guard");
                attackable.setTitle(value);
                actual.set(attackable.getTitle());
            });

            assertThat(actual.get()).isNull();
        }

        @Test
        void setTitle_shouldKeepTheTitle_whenItHasText() {
            final AtomicReference<String> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable attackable = new TestAttackable();
                attackable.setTitle(" Guard ");
                actual.set(attackable.getTitle());
            });

            assertThat(actual.get()).isEqualTo(" Guard ");
        }
    }

    @Nested
    class DoAttack {
        @Test
        void doAttack_shouldIgnoreAReentrantCall() {
            final AtomicReference<ReentrantAttackable> actual = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final ReentrantAttackable attackable = new ReentrantAttackable();
                attackable.doAttack(new TestAttackable());
                actual.set(attackable);
            });

            assertThat(actual.get().attackChecks)
                    .as("only the outer attack reaches the hook")
                    .isEqualTo(1);
        }
    }

    @Nested
    class CanUseRangeWeapon {
        @ParameterizedTest(name = "bow {0}")
        @CsvSource({"true, arrows", "false, bolts"})
        void canUseRangeWeapon_shouldEquipTheAmmunitionOfTheWeapon(boolean bow, String expected) {
            final Weapon weapon = mock(Weapon.class);
            when(weapon.isRange()).thenReturn(true);
            when(weapon.isBow()).thenReturn(bow);
            when(weapon.isCrossBow()).thenReturn(!bow);

            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                final RangeShooter shooter = new RangeShooter(weapon);
                shooter.canUseRangeWeapon();
                return shooter.loaded;
            });

            assertThat(actual).containsExactly(expected);
        }
    }

    @Nested
    class DoCast {
        @Test
        void doCast_shouldHandEachCastAnEventOfItsOwn() {
            final List<OnCreatureSkillUse> events = new ArrayList<>();
            final Skill first = castSkill(1_000);
            final Skill second = castSkill(1_001);

            WorldLoopExtension.runInPass(() -> {
                final TestAttackable caster = new TestAttackable();
                caster.setCurrentHp(100);
                caster.addListener(new FunctionEventListener(
                        caster,
                        EventType.ON_CREATURE_SKILL_USE,
                        (OnCreatureSkillUse event) -> {
                            events.add(event);
                            return new TerminateReturn(true, false, false);
                        },
                        this));
                final TestAttackable target = new TestAttackable();
                caster.doCast(first, target, List.of(target));
                caster.doCast(second, target, List.of(target));
            });

            assertThat(events).extracting(OnCreatureSkillUse::skill).containsExactly(first, second);
        }

        // The Skill constructor loads the skill trees from the datapack in the working directory.
        private static Skill castSkill(int id) {
            return new Skill(new StatSet(Map.of("skill_id", id, "level", 1, "operateType", SkillOperateType.A1)));
        }
    }

    private static final class RangeShooter extends TestAttackable {
        private final Weapon weapon;
        private final List<String> loaded = new ArrayList<>();

        private RangeShooter(Weapon weapon) {
            this.weapon = weapon;
        }

        @Override
        public boolean isPlayer() {
            return true;
        }

        @Override
        public Weapon getActiveWeaponItem() {
            return weapon;
        }

        @Override
        protected boolean checkAndEquipArrows() {
            loaded.add("arrows");
            return true;
        }

        @Override
        protected boolean checkAndEquipBolts() {
            loaded.add("bolts");
            return true;
        }
    }

    private static final class ReentrantAttackable extends TestAttackable {
        private int attackChecks;

        @Override
        public boolean isAttackDisabled() {
            attackChecks++;
            if (attackChecks == 1) {
                doAttack(new TestAttackable());
            }

            return true;
        }
    }

    private static Creature attackableOnTheLoop() {
        final AtomicReference<Creature> creature = new AtomicReference<>();
        WorldLoopExtension.runInPass(() -> creature.set(new TestAttackable()));
        assertThat(creature.get()).as("attackable built on the loop").isNotNull();
        return creature.get();
    }

    @Nested
    class TeleToLocation {
        @Test
        void teleToLocation_shouldTellThatItStarts_whileTheCreatureIsStillWhereItWas() {
            final Player player = mock(Player.class);
            when(player.isOnline()).thenReturn(true);
            when(player.getAI()).thenReturn(mock(PlayerAI.class));
            when(player.getPort()).thenReturn(mock(ClientPort.class));
            doCallRealMethod().when(player).teleToLocation(1, 2, 3, 0, -1, 0);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class);
                        MockedStatic<Geo> _ = mockStatic(Geo.class)) {
                    events.when(() -> DomainEvents.publish(new TeleportStarted(player)))
                            .then(_ -> {
                                verify(player, never()).decayMe();
                                return null;
                            });

                    player.teleToLocation(1, 2, 3, 0, -1, 0);

                    events.verify(() -> DomainEvents.publish(new TeleportStarted(player)));
                }
            });

            verify(player).decayMe();
        }
    }
}
