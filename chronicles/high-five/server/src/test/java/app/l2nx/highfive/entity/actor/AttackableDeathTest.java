/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static app.l2nx.highfive.entity.WorldTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.combat.CreatureDied;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock("GameSettings.RATES")
class AttackableDeathTest {
    private final List<String> log = new ArrayList<>();
    private int partyRange;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        partyRange = PlayerConfig.ALT_PARTY_RANGE;
        PlayerConfig.ALT_PARTY_RANGE = 1_500;
    }

    @AfterEach
    void restoreConfig() {
        PlayerConfig.ALT_PARTY_RANGE = partyRange;
    }

    @Nested
    class CalculateRewards {
        @Test
        void calculateRewards_shouldDropInTheSideEffectPhase_whenTheCorpseIsDeletedInTheSameStack() {
            final Player killer = player(0x7ffe_0101);

            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                standAt(mob, killer);
                mob.addDamageHate(killer, 100, 1);
                mob.calculateRewards(killer);
                mob.clearAggroList();
                log.add("death stack done");
            });

            assertThat(log).containsExactly("death stack done", "drop:" + 0x7ffe_0101);
        }

        @Test
        void calculateRewards_shouldUseTheDamageAtDeath_whenTheCorpseIsHitInTheSamePass() {
            final Player killer = player(0x7ffe_0102);
            final Player late = player(0x7ffe_0103);

            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                standAt(mob, killer, late);
                mob.addDamageHate(killer, 100, 1);
                mob.calculateRewards(late);
                mob.addDamageHate(late, 10_000, 1);
            });

            assertThat(log).containsExactly("drop:" + 0x7ffe_0102);
        }

        @Test
        void calculateRewards_shouldKeepTheVitalityOfTheMaxHpAtDeath_whenAMaxHpBuffStopsInTheSameStack() {
            final Player killer = player(0x7ffe_0105);
            final Party party = mock(Party.class);
            when(killer.getParty()).thenReturn(party);
            when(killer.getLevel()).thenReturn(70);
            doAnswer(call -> {
                        final List<Player> target = call.getArgument(0);
                        target.add(killer);
                        return null;
                    })
                    .when(party)
                    .collectMembers(any());
            final AtomicReference<RecordingAttackable> dead = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                dead.set(mob);
                standAt(mob, killer);
                mob.setMustRewardExpSp(true);
                mob.maxHp = 2_000;
                mob.addDamageHate(killer, 1_500, 1);
                mob.calculateRewards(killer);
                mob.maxHp = 1_000;
            });

            final ArgumentCaptor<Integer> level = ArgumentCaptor.forClass(Integer.class);
            final ArgumentCaptor<Long> damage = ArgumentCaptor.forClass(Long.class);
            final ArgumentCaptor<Integer> maxHp = ArgumentCaptor.forClass(Integer.class);
            verify(party)
                    .distributeXpAndSp(
                            anyDouble(),
                            anyDouble(),
                            anyList(),
                            level.capture(),
                            damage.capture(),
                            any(Attackable.class),
                            maxHp.capture(),
                            anyBoolean());
            final AtomicReference<Float> actual = new AtomicReference<>();
            WorldLoopExtension.runInPass(() ->
                    actual.set(dead.get().getVitalityPoints(level.getValue(), damage.getValue(), maxHp.getValue())));

            assertThat(actual.get()).isEqualTo(-15f);
        }
    }

    /** Or a skill put on a rival would take its share of the monster. */
    @Nested
    class SparedMeanwhile {
        @ParameterizedTest(name = "{0}")
        @MethodSource("spared")
        void calculateRewards_shouldCountWhatWasDealtBefore(BiConsumer<Player, Boolean> spare) {
            final Player first = player(0x7ffe_010b);
            final Player second = player(0x7ffe_010c);
            for (Player player : List.of(first, second)) {
                when(player.isSpawned()).thenReturn(true);
            }

            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                standAt(mob, first, second);
                mob.addDamageHate(first, 900, 1);
                spare.accept(first, true);
                mob.getHating(first);
                spare.accept(first, false);
                mob.addDamageHate(second, 100, 1);
                mob.calculateRewards(second);
            });

            assertThat(log).containsExactly("drop:" + 0x7ffe_010b);
        }

        /** A rival has made the first invulnerable, and it still is when the second kills the raid. */
        @Test
        void calculateRewards_shouldPayBothOfARaid_whenOneIsInvulnerableAtItsDeath() {
            final Player first = player(0x7ffe_010f);
            final Player second = player(0x7ffe_0110);
            final WorldRegion region = mock(WorldRegion.class);
            when(region.isSurroundingRegion(region)).thenReturn(true);

            try (ChangedSetting<RatesSettings> _ = ChangedSetting.of(GameSettings.RATES, new String[0])) {
                WorldLoopExtension.runInPass(() -> {
                    final RecordingAttackable raid = new RecordingAttackable(log);
                    raid.setIsRaid(true);
                    standAt(raid, first, second);
                    raid.setWorldRegion(region);
                    raid.setMustRewardExpSp(true);
                    for (Player player : List.of(first, second)) {
                        when(player.isSpawned()).thenReturn(true);
                        when(player.getLevel()).thenReturn(raid.getLevel());
                        when(player.getWorldRegion()).thenReturn(region);
                        when(player.calcStat(any(), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));
                    }
                    raid.addDamageHate(first, 600, 1);
                    raid.addDamageHate(second, 200, 1);
                    when(first.isInvul()).thenReturn(true);
                    assertThat(raid.getHating(first)).isZero();
                    raid.addDamageHate(second, 200, 1);
                    raid.calculateRewards(second);
                });
            }

            assertThat(log).containsExactly("drop:" + 0x7ffe_010f);
            verify(first).addExpAndSp(eq(2_646d), anyDouble(), anyBoolean());
            verify(second).addExpAndSp(eq(1_764d), anyDouble(), anyBoolean());
        }

        static Stream<Named<BiConsumer<Player, Boolean>>> spared() {
            return Stream.of(
                    Named.of(
                            "invulnerable",
                            (player, on) -> when(player.isInvul()).thenReturn(on)),
                    Named.of(
                            "invisible",
                            (player, on) -> when(player.isInvisible()).thenReturn(on)),
                    Named.of(
                            "on its way by teleport",
                            (player, on) -> when(player.isSpawned()).thenReturn(!on)));
        }
    }

    /** What a servant has dealt counts for its owner, whether it lives or has fallen. */
    @Nested
    class Servants {
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);

        @AfterEach
        void restore() {
            rateSettings.close();
        }

        @ParameterizedTest(name = "the servant has fallen: {0}")
        @ValueSource(booleans = {false, true})
        void calculateRewards_shouldCountTheDamageOfAServantOnce(boolean fallen) {
            final Player owner = player(0x7ffe_010d);
            final Player other = player(0x7ffe_010e);
            final Summon servant = mock(Summon.class);
            when(servant.controller()).thenReturn(owner);
            final WorldRegion region = mock(WorldRegion.class);
            when(region.isSurroundingRegion(region)).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                standAt(mob, owner, other);
                mob.setWorldRegion(region);
                mob.setMustRewardExpSp(true);
                for (Player player : List.of(owner, other)) {
                    when(player.isSpawned()).thenReturn(true);
                    when(player.getLevel()).thenReturn(mob.getLevel());
                    when(player.getWorldRegion()).thenReturn(region);
                    when(player.calcStat(any(), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));
                }
                mob.addDamageHate(servant, 400, 1);
                mob.addDamageHate(owner, 100, 1);
                mob.addDamageHate(other, 500, 1);
                if (fallen) {
                    mob.handOver(servant, owner);
                }
                mob.calculateRewards(other);
            });

            verify(owner).addExpAndSp(eq(2_205d), anyDouble(), anyBoolean());
            verify(other).addExpAndSp(eq(2_205d), anyDouble(), anyBoolean());
        }
    }

    @Nested
    class PayLater {
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
        private BusyMassWork crowd;

        @BeforeEach
        void letACrowdTakeTheTime() {
            crowd = new BusyMassWork();
        }

        @AfterEach
        void restore() {
            rateSettings.close();
            crowd.close();
        }

        @Test
        void calculateRewards_shouldPayWhatWasDueAtTheDeath_whenThePlayerChangesBeforeItsTurn() {
            final Player first = player(0x7ffe_0107);
            final Player second = player(0x7ffe_0108);
            final WorldRegion region = mock(WorldRegion.class);
            when(region.isSurroundingRegion(region)).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                standAt(mob, first, second);
                mob.setWorldRegion(region);
                mob.setMustRewardExpSp(true);
                for (Player player : List.of(first, second)) {
                    when(player.getLevel()).thenReturn(mob.getLevel());
                    when(player.getWorldRegion()).thenReturn(region);
                    when(player.calcStat(any(), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));
                    mob.addDamageHate(player, 500, 1);
                }
                mob.calculateRewards(first);
            });
            verify(second, never()).addExpAndSp(anyDouble(), anyDouble(), anyBoolean());

            when(second.getLevel()).thenReturn(1_000);
            when(second.isDead()).thenReturn(true);
            when(second.getX()).thenReturn(1_000_000);
            crowd.end();

            verify(first).addExpAndSp(eq(2_205d), anyDouble(), anyBoolean());
            verify(second).addExpAndSp(eq(2_205d), anyDouble(), anyBoolean());
        }
    }

    @Nested
    class DoDie {
        @Test
        void doDie_shouldNotifyTheKillAfterTheDrop_whenTheKillHasNoDelay() {
            final Player killer = player(0x7ffe_0104);
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));

            try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class)) {
                zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
                die(killer);
            }
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(log).containsExactly("steps", "drop:" + 0x7ffe_0104, "kill");
        }

        @Test
        void doDie_shouldPublishTheDeathOnceAndBeforeItsSteps_whenTheCreatureIsKilledTwice() {
            final Player killer = player(0x7ffe_0106);

            withDeathsLogged(mob -> {
                standAt(mob, killer);
                mob.doDie(killer);
                mob.doDie(killer);
            });

            assertThat(log.stream().filter(entry -> !entry.startsWith("drop"))).containsExactly("died", "steps");
        }

        @Test
        void onDecay_shouldTellOfTheKillFirst_andOnlyOnce_whenTheBodyIsConsumed() {
            final Player killer = player(0x7ffe_0107);

            withABody(killer, mob -> WorldLoopExtension.runInPass(mob::onDecay));

            assertThat(log).filteredOn(entry -> entry.startsWith("kill")).containsExactly("kill of 7");
        }

        @Test
        void deleteMe_shouldLeaveTheNewsOfTheKillToItsTime() {
            final Player killer = player(0x7ffe_0108);

            withABody(killer, mob -> {
                WorldLoopExtension.runInPass(mob::deleteMe);
                assertThat(log).noneMatch(entry -> entry.startsWith("kill"));
            });

            assertThat(log).filteredOn(entry -> entry.startsWith("kill")).containsExactly("kill of 0");
        }

        /** What a script keeps on the mob is a 7 as long as the mob lives, and 0 for whoever comes too late. */
        @Test
        void isKillUntold_shouldLastFromTheDeath_untilTheScriptsAnswer() {
            final Player killer = player(0x7ffe_010a);
            final AtomicReference<RecordingAttackable> body = new AtomicReference<>();

            withABody(killer, mob -> {
                body.set(mob);
                assertThat(WorldLoopExtension.<Boolean>callInPass(mob::isKillUntold))
                        .isTrue();
            });

            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> body.get().isKillUntold()))
                    .isFalse();
        }

        private void withABody(Player killer, Consumer<RecordingAttackable> end) {
            final ScriptState<AtomicInteger> mark = ScriptState.of(AtomicInteger.class, AtomicInteger::new);
            final AtomicReference<RecordingAttackable> body = new AtomicReference<>();
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));

            try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
                zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                WorldLoopExtension.runInPass(() -> {
                    final RecordingAttackable mob = new RecordingAttackable(log);
                    body.set(mob);
                    standAt(mob, killer);
                    mark.of(mob).set(7);
                    mob.addListener(new ConsumerEventListener(
                            mob,
                            EventType.ON_ATTACKABLE_KILL,
                            (OnAttackableKill kill) ->
                                    log.add("kill of " + mark.of(mob).get()),
                            this));
                    mob.addDamageHate(killer, 100, 1);
                    mob.doDie(killer);
                });
                end.accept(body.get());
                WorldLoopExtension.passAfter(Duration.ofSeconds(3));
            }
        }

        private void withDeathsLogged(Consumer<RecordingAttackable> deaths) {
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
                        MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                    zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
                    events.when(() -> DomainEvents.publish(any(CreatureDied.class)))
                            .then(_ -> log.add("died"));
                    deaths.accept(new RecordingAttackable(log));
                }
            });
        }

        private void die(Player killer) {
            WorldLoopExtension.runInPass(() -> {
                final RecordingAttackable mob = new RecordingAttackable(log);
                standAt(mob, killer);
                mob.setOnKillDelay(0);
                mob.addListener(new ConsumerEventListener(
                        mob, EventType.ON_ATTACKABLE_KILL, (OnAttackableKill kill) -> log.add("kill"), this));
                mob.addDamageHate(killer, 100, 1);
                mob.doDie(killer);
            });
        }
    }

    private static void standAt(Attackable mob, Player... players) {
        for (Player player : players) {
            when(player.getX()).thenReturn(mob.getX());
            when(player.getY()).thenReturn(mob.getY());
            when(player.getZ()).thenReturn(mob.getZ());
        }
    }

    private static final class RecordingAttackable extends TestAttackable {
        private final List<String> log;
        private final CreatureAI ai = mock(CreatureAI.class);
        private int maxHp = 1_000;

        private RecordingAttackable(List<String> log) {
            this.log = log;
            setMustRewardExpSp(false);
        }

        @Override
        public CreatureAI getAI() {
            return ai;
        }

        // One of the first steps of a death.
        @Override
        public void setTarget(WorldObject object) {
            log.add("steps");
            super.setTarget(object);
        }

        @Override
        public int getMaxHp() {
            return maxHp;
        }

        @Override
        public long getExpReward(int level) {
            return 4_410;
        }

        @Override
        public void doItemDrop(Creature mainDamageDealer) {
            log.add("drop:" + mainDamageDealer.getObjectId());
        }
    }
}
