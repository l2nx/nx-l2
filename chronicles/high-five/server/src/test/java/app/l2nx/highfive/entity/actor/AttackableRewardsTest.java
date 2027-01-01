/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static app.l2nx.highfive.entity.WorldTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.EventDropManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
@ResourceLock("GameSettings.RATES")
class AttackableRewardsTest {
    private static final int EXP = 4_410;
    private static final int SP = 1_000;

    private final EventDropManager eventDrops = mock(EventDropManager.class);
    private final List<Creature> dropped = new ArrayList<>();
    private final Player leader = player(0x7ffe_0201);
    private final Player second = player(0x7ffe_0202);
    private final Player third = player(0x7ffe_0203);
    private final Player stranger = player(0x7ffe_0204);
    private ChangedSetting<RatesSettings> rates;
    private MockedStatic<EventDropManager> eventDropManager;

    @BeforeEach
    void setUp() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        rates = ChangedSetting.of(GameSettings.RATES, new String[0]);
        eventDropManager = mockStatic(EventDropManager.class);
        eventDropManager.when(EventDropManager::getInstance).thenReturn(eventDrops);
        for (Player player : List.of(leader, second, third, stranger)) {
            when(player.isSpawned()).thenReturn(true);
        }
    }

    @AfterEach
    void tearDown() {
        eventDropManager.close();
        rates.close();
    }

    @Nested
    class Drop {
        @ParameterizedTest(name = "600 of the servitors of a party, {0} of a stranger, the party gets it: {1}")
        @CsvSource({"350, true", "700, false"})
        void doDie_shouldCountTheServitorsOfAPartyForIt(int ofTheStranger, boolean toTheParty) {
            final Party party = party(leader, second, third);

            kill(stranger, mob -> {
                for (Player member : List.of(leader, second, third)) {
                    mob.addDamageHate(servitorOf(member, party), 200, 1);
                }
                mob.addDamageHate(stranger, ofTheStranger, 1);
            });

            assertDropsGoTo(toTheParty ? leader : stranger);
        }

        @ParameterizedTest(name = "the servitor has fallen: {0}")
        @ValueSource(booleans = {false, true})
        void doDie_shouldCountAServitorOnce(boolean fallen) {
            final Party party = party(leader, second);

            kill(stranger, mob -> {
                final Summon servitor = servitorOf(second, party);
                mob.addDamageHate(servitor, 200, 1);
                mob.addDamageHate(leader, 200, 1);
                mob.addDamageHate(stranger, 500, 1);
                if (fallen) {
                    mob.handOver(servitor, second);
                }
            });

            assertDropsGoTo(stranger);
        }

        @ParameterizedTest(name = "the best dealer is online: {0}")
        @ValueSource(booleans = {true, false})
        void doDie_shouldGiveBothDropsToTheBestDealer_whoIsOnline(boolean online) {
            when(leader.isOnline()).thenReturn(online);

            kill(stranger, mob -> {
                mob.addDamageHate(leader, 900, 1);
                mob.addDamageHate(second, 400, 1);
                mob.addDamageHate(stranger, 100, 1);
            });

            assertDropsGoTo(online ? leader : second);
        }

        @Test
        void doDie_shouldGiveBothDropsToAParty_whenOnlyOneWhoHasLeftDealtMore() {
            party(second, third);
            when(leader.isOnline()).thenReturn(false);

            kill(stranger, mob -> {
                mob.addDamageHate(leader, 900, 1);
                mob.addDamageHate(second, 250, 1);
                mob.addDamageHate(third, 250, 1);
                mob.addDamageHate(stranger, 300, 1);
            });

            assertDropsGoTo(second);
        }

        @ParameterizedTest(name = "a servitor has dealt it: {0}")
        @ValueSource(booleans = {false, true})
        void doDie_shouldGiveBothDropsToWhoStruckLast_whenTheOnlyDealerHasLeft(boolean servitor) {
            when(leader.isOnline()).thenReturn(false);

            kill(stranger, mob -> mob.addDamageHate(servitor ? servitorOf(leader, null) : leader, 900, 1));

            assertDropsGoTo(stranger);
        }

        /** Its poison has killed the monster. */
        @Test
        void doDie_shouldGiveTheDropsToNobody_whenTheOnlyOneWhoStruckItHasLeft() {
            when(leader.isOnline()).thenReturn(false);

            kill(leader, mob -> mob.addDamageHate(leader, 900, 1));

            assertDropsGoTo(null);
        }

        private void assertDropsGoTo(Player receiver) {
            assertThat(dropped).containsExactly(receiver);
            verify(eventDrops).doEventDrop(same(receiver), any());
        }
    }

    @Nested
    class Experience {
        @ParameterizedTest(name = "{0} of 1,000: {1} experience, {2} SP")
        @CsvSource({"500, 2205, 500", "1000, 4410, 1000"})
        void doDie_shouldPayAPartyItsShareOfTheDamage(int damage, double exp, double sp) {
            final Party party = party(leader, second);

            kill(leader, mob -> {
                mob.setMustRewardExpSp(true);
                when(leader.getLevel()).thenReturn(mob.getLevel());
                mob.addDamageHate(leader, damage, 1);
                if (damage < 1_000) {
                    mob.addDamageHate(stranger, 1_000 - damage, 1);
                }
            });

            verify(party)
                    .distributeXpAndSp(eq(exp), eq(sp), anyList(), anyInt(), anyLong(), any(), anyInt(), anyBoolean());
        }
    }

    private void kill(Player lastAttacker, Consumer<PayingMonster> fight) {
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
        try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class)) {
            zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
            WorldLoopExtension.runInPass(() -> {
                final PayingMonster mob = new PayingMonster();
                for (Player player : List.of(leader, second, third, stranger)) {
                    when(player.getX()).thenReturn(mob.getX());
                    when(player.getY()).thenReturn(mob.getY());
                    when(player.getZ()).thenReturn(mob.getZ());
                }
                fight.accept(mob);
                mob.doDie(lastAttacker);
            });
        }
    }

    private static Party party(Player... members) {
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(members[0]);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
        }
        return party;
    }

    private static Summon servitorOf(Player owner, Party party) {
        final Summon servitor = mock(Summon.class);
        when(servitor.controller()).thenReturn(owner);
        when(servitor.getParty()).thenReturn(party);
        // It fights beside its owner.
        final int x = owner.getX();
        final int y = owner.getY();
        final int z = owner.getZ();
        when(servitor.getX()).thenReturn(x);
        when(servitor.getY()).thenReturn(y);
        when(servitor.getZ()).thenReturn(z);
        return servitor;
    }

    private final class PayingMonster extends Monster {
        private PayingMonster() {
            super(TestAttackable.template());
            setMustRewardExpSp(false);
        }

        @Override
        public long getExpReward(int level) {
            return EXP;
        }

        @Override
        public int getSpReward(int level) {
            return SP;
        }

        @Override
        public void doItemDrop(Creature receiver) {
            dropped.add(receiver);
        }
    }
}
