/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.item.ItemAugmentationRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.ItemVariableRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemManagerTest {
    private static final int EVENT_ITEM = 20_000_001;
    private static final int OTHER_EVENT_ITEM = 20_000_002;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final ItemRepository items = mock(ItemRepository.class);
    private final ClanRepository clans = mock(ClanRepository.class);
    private final WorldMail worldMail = mock(WorldMail.class);
    private final EtcItem eventTemplate =
            new EtcItem(new StatSet(Map.of("item_id", EVENT_ITEM, "name", "Event Token")));
    private final List<Item> spawned = new ArrayList<>();
    private final UUID ownerId = EntityIds.next();

    private ItemManager manager;

    @BeforeEach
    void createManager() {
        new IdManager(registry);
        new CharSummonTable(mock(PetRepository.class), mock(CharacterSummonRepository.class));
        manager = new ItemManager(
                items,
                mock(ItemAugmentationRepository.class),
                mock(ItemElementalRepository.class),
                mock(ItemVariableRepository.class),
                registry,
                worldMail,
                mock(BackgroundQueries.class));
    }

    @AfterEach
    void forgetItems() {
        WorldLoopExtension.runInPass(() -> spawned.forEach(World::removeObject));
    }

    @Nested
    class DestroyItemsOfTemplates {
        @Test
        void destroyItemsOfTemplates_shouldDestroyItemInMemory_whenClanWarehouseHoldsIt() {
            final ItemContainer warehouse = loadClanWarehouse();
            final Item token = item();
            WorldLoopExtension.runInPass(() -> warehouse.addItem(ItemProcessType.NONE, token, null, null));

            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));

            assertThat(WorldLoopExtension.callInPass(warehouse::getItems)).doesNotContain(token);
            assertThat(WorldLoopExtension.callInPass(token::getCount)).isZero();
            assertThat(WorldLoopExtension.callInPass(token::getItemLocation)).isEqualTo(ItemLocation.VOID);
            assertThat(findObject(objectIdOf(token))).isNull();
            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldPurgeTheMailOnce_forAllTheTemplates() {
            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM, OTHER_EVENT_ITEM)));

            verify(worldMail).purgeItemTemplates(List.of(EVENT_ITEM, OTHER_EVENT_ITEM));
            verify(items).deleteByItemIdExcept(OTHER_EVENT_ITEM, List.of(), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldKeepRowOfLoadedItem_whenNoContainerHoldsIt() {
            final Item inTransit = item();

            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));

            final int inTransitId = objectIdOf(inTransit);
            assertThat(findObject(inTransitId)).isSameAs(inTransit);
            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(inTransitId), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldRemoveItemFromGround_whenItLiesThere() {
            final Item dropped = item();

            final boolean spawnedAfter = WorldLoopExtension.callInPass(() -> {
                dropped.setSpawned(true);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
                return dropped.isSpawned();
            });

            assertThat(spawnedAfter).isFalse();
            assertThat(findObject(objectIdOf(dropped))).isNull();
            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldKeepTheRowsOfABusyOwner_andDestroyThemOnceItIsSettled() {
            when(items.findOwnersOfTemplate(EVENT_ITEM, Set.of(ownerId))).thenReturn(Set.of(ownerId));
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of(ownerId));
            verify(items, never()).deleteOfOwnerByItemIdExcept(EVENT_ITEM, ownerId, List.of());
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(ownerId));

            verify(items).deleteOfOwnerByItemIdExcept(EVENT_ITEM, ownerId, List.of());
            verify(items, never()).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldKeepOnlyTheSettledOwnersStillLoadedItems_whenItSettles() {
            when(items.findOwnersOfTemplate(EVENT_ITEM, Set.of(ownerId))).thenReturn(Set.of(ownerId));
            final Item owned = item();
            final Item foreign = item();
            WorldLoopExtension.runInPass(() -> {
                owned.setOwnerId(registry.handleOf(ownerId));
                foreign.setOwnerId(registry.handleOf(EntityIds.next()));
                WorldPartition.loadedCharacters().startLoading(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(ownerId));

            verify(items).deleteOfOwnerByItemIdExcept(EVENT_ITEM, ownerId, List.of(objectIdOf(owned)));
        }

        @Test
        void destroyItemsOfTemplates_shouldDestroyTheOwnersItemsAndThenPurgeTheMail_whenItsTransactionEnds() {
            final Item pending = item();
            WorldLoopExtension.runInPass(() -> {
                pending.setOwnerId(registry.handleOf(ownerId));
                WorldPartition.inFlightAggregates().tryBegin(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(objectIdOf(pending)), Set.of());
            verify(items, never()).deleteOfOwnerByItemIdExcept(EVENT_ITEM, ownerId, List.of());
            verify(worldMail, never()).purgeItemTemplates(List.of(EVENT_ITEM));
            WorldLoopExtension.runInPass(() -> {
                World.removeObject(pending);
                WorldPartition.inFlightAggregates().end(ownerId);
            });

            final InOrder order = inOrder(items, worldMail);
            order.verify(items).deleteOfOwnerByItemIdExcept(EVENT_ITEM, ownerId, List.of());
            order.verify(worldMail).purgeItemTemplates(List.of(EVENT_ITEM));
        }

        @Test
        void destroyItemsOfTemplates_shouldThrowAndKeepRows_whenCalledOffTheWorldLoop() {
            final Item token = item();

            assertThatThrownBy(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");

            assertThat(findObject(objectIdOf(token))).isSameAs(token);
            verifyNoInteractions(items, worldMail);
        }
    }

    private ItemContainer loadClanWarehouse() {
        final int clanId = registry.allocateTransient();
        // A stored clan's warehouse writes its unheld items, as any holder with a row does.
        when(items.save(any(ItemEntity.class))).thenAnswer(call -> call.getArgument(0));
        when(clans.findAll())
                .thenReturn(List.of(ClanRow.builder()
                        .id(registry.idOf(clanId))
                        .name("Warehouse")
                        .leaderCharacterId(EntityIds.next())
                        .build()));
        final ClanTable table = new ClanTable(
                clans,
                mock(ClanNoticeRepository.class),
                mock(ClanRankPrivilegeRepository.class),
                mock(ClanSkillRepository.class),
                mock(ClanSubPledgeRepository.class),
                mock(ClanWarRepository.class),
                mock(CastleStateRepository.class),
                mock(CharacterRepository.class),
                mock(JdbcAggregateOperations.class),
                registry,
                mock(BackgroundQueries.class),
                mock(PlayerPersistenceManager.class));
        return WorldLoopExtension.callInPass(() -> {
            table.load();
            return table.getClan(clanId).getWarehouse();
        });
    }

    private static WorldObject findObject(int objectId) {
        return WorldLoopExtension.callInPass(() -> World.findObject(objectId));
    }

    private static int objectIdOf(WorldObject object) {
        return WorldLoopExtension.callInPass(object::getObjectId);
    }

    private Item item() {
        final Item item = WorldLoopExtension.callInPass(() -> {
            final Item created = new Item(registry.allocateTransient(), eventTemplate);
            World.addObject(created);
            return created;
        });
        spawned.add(item);
        return item;
    }
}
