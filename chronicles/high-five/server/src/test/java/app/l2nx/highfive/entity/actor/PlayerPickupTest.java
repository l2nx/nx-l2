/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.DropProtection;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerPickupTest {
    private static final int CURSED_WEAPON = 8190;

    private final List<String> events = new ArrayList<>();
    private final Player picker = mock(Player.class);
    private final Item dropped = mock(Item.class);
    private final CursedWeaponsManager cursedWeapons = mock(CursedWeaponsManager.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private ItemHolding dropper;

    private record Character(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Recording implements PartWriter<Integer> {
        private final String name;

        private Recording(String name) {
            this.name = name;
        }

        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            events.add(name);
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    @BeforeEach
    void pickerFacesADroppedItem() throws ReflectiveOperationException {
        final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(_ -> {
            events.add("begin");
            return mock(TransactionStatus.class);
        });
        doAnswer(_ -> events.add("commit")).when(transactions).commit(any());
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));

        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        final FortSiegeManager forts = mock(FortSiegeManager.class);
        final MockedStatic<FortSiegeManager> fortBridge = mockStatic(FortSiegeManager.class);
        fortBridge.when(FortSiegeManager::getInstance).thenReturn(forts);
        bridges.add(fortBridge);
        final MockedStatic<CursedWeaponsManager> cursedBridge = mockStatic(CursedWeaponsManager.class);
        cursedBridge.when(CursedWeaponsManager::getInstance).thenReturn(cursedWeapons);
        bridges.add(cursedBridge);

        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.validateCapacity(dropped)).thenReturn(true);
        install("inventory", inventory);
        when(picker.getAI()).thenReturn(mock(PlayerAI.class));
        when(picker.getPort()).thenReturn(ClientPort.DETACHED);
        doCallRealMethod().when(picker).doPickupItem(any());

        final DropProtection protection = mock(DropProtection.class);
        when(protection.tryPickUp(picker)).thenReturn(true);
        when(dropped.isItem()).thenReturn(true);
        when(dropped.isSpawned()).thenReturn(true);
        when(dropped.getDropProtection()).thenReturn(protection);
        when(dropped.getTemplate()).thenReturn(mock(ItemTemplate.class));
        dropper = registered("dropper");
        when(dropped.getHolder()).thenReturn(dropper);
    }

    @AfterEach
    void releaseSingletons() {
        bridges.forEach(MockedStatic::close);
    }

    @Nested
    class DoPickupItem {
        @Test
        void doPickupItem_shouldCommitThePickerWithTheDropper_inOneTransaction() {
            final Bag bag = new Bag(registered("picker"));
            doAnswer(_ -> bag.addItem(ItemProcessType.PICKUP, dropped, null, null))
                    .when(picker)
                    .addItem(ItemProcessType.PICKUP, dropped, null, true);

            WorldLoopExtension.runInPass(() -> picker.doPickupItem(dropped));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(events).containsExactly("begin", "dropper", "picker", "commit");
        }

        @Test
        void doPickupItem_shouldCommitTheLooterThePartyChoseWithTheDropper_inOneTransaction()
                throws ReflectiveOperationException {
            final Bag bag = new Bag(registered("looter"));
            final Party party = mock(Party.class);
            when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);
            doAnswer(_ -> bag.addItem(ItemProcessType.LOOT, dropped, null, null))
                    .when(party)
                    .distributeItem(picker, dropped);
            install("party", party);
            when(picker.isInParty()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> picker.doPickupItem(dropped));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(events).containsExactly("begin", "dropper", "looter", "commit");
        }

        @Test
        void doPickupItem_shouldSaveNobodyAtOnce_whenThePartySharesAFreshDrop() throws ReflectiveOperationException {
            when(dropped.getHolder()).thenReturn(null);
            final ItemHolding looter = registered("looter");
            final ItemHolding otherLooter = registered("other looter");
            final Party party = mock(Party.class);
            when(party.getDistributionType()).thenReturn(PartyDistributionType.RANDOM);
            doAnswer(_ -> {
                        WorldPartition.writeBehind().join(looter.characterId());
                        WorldPartition.writeBehind().join(otherLooter.characterId());
                        return null;
                    })
                    .when(party)
                    .distributeItem(picker, dropped);
            install("party", party);
            when(picker.isInParty()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> picker.doPickupItem(dropped));
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(party).distributeItem(picker, dropped);
            assertThat(events).isEmpty();
        }

        @Test
        void doPickupItem_shouldCommitThePickerWithTheWeapon_whenAMonsterDroppedACursedOne() {
            when(dropped.getHolder()).thenReturn(null);
            when(dropped.getId()).thenReturn(CURSED_WEAPON);
            when(cursedWeapons.isCursed(CURSED_WEAPON)).thenReturn(true);
            final ItemHolding holding = registered("picker");
            final ItemHolding weapons = registered("cursed weapons");
            doAnswer(_ -> {
                        WorldPartition.writeBehind().join(holding.characterId());
                        WorldPartition.writeBehind().join(weapons.characterId());
                        return null;
                    })
                    .when(picker)
                    .addItem(ItemProcessType.PICKUP, dropped, null, true);

            WorldLoopExtension.runInPass(() -> picker.doPickupItem(dropped));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(events).containsExactly("begin", "picker", "cursed weapons", "commit");
        }
    }

    private ItemHolding registered(String name) {
        final UUID characterId = EntityIds.next();
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .register(new Character(
                        characterId,
                        List.of(new AggregatePart<>(
                                "levels",
                                Map.of("level", 1),
                                () -> Map.of("level", 2),
                                new Recording(name),
                                held -> Map.of())))));
        return new ItemHolding(() -> characterId, _ -> {});
    }

    private void install(String name, Object value) throws ReflectiveOperationException {
        final Field field = Player.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(picker, value);
    }

    private static final class Bag extends ItemContainer {
        private final ItemHolding holding;

        private Bag(ItemHolding holding) {
            this.holding = holding;
        }

        @Override
        protected ItemHolding holder() {
            return holding;
        }

        @Override
        protected Creature getOwner() {
            return null;
        }

        @Override
        protected ItemLocation getBaseLocation() {
            return ItemLocation.INVENTORY;
        }
    }
}
