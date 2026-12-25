/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.MassWork;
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
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.siege.CastleMercenariesAggregate;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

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

    private final List<Runnable> offLoop = new ArrayList<>();
    private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);

    private ItemManager manager;
    private MockedStatic<PlayerPersistenceManager> persistenceBridge;

    @BeforeEach
    void createManager() {
        new IdManager(registry);
        // A stored character has a handle from the start, as the name table gives every one.
        registry.handleOf(ownerId);
        new CharSummonTable(mock(PetRepository.class), mock(CharacterSummonRepository.class));
        persistenceBridge = mockStatic(PlayerPersistenceManager.class);
        persistenceBridge.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
        manager = new ItemManager(
                items, registry, worldMail, new BackgroundQueries(offLoop::add, mock(TaskScheduler.class)));
    }

    @AfterEach
    void forgetItems() {
        // The loop outlives the test: whoever is left in memory, loading or in flight would keep its rows in the next
        // one.
        WorldLoopExtension.runInPass(() -> {
            spawned.forEach(LiveItems::remove);
            WorldPartition.writeBehind()
                    .aggregates()
                    .forEach(aggregate -> WorldPartition.writeBehind().unregister(aggregate.id()));
            if (WorldPartition.loadedCharacters().isBusy(ownerId)) {
                WorldPartition.loadedCharacters().loadEnded(ownerId);
            }
            if (WorldPartition.inFlightAggregates().isInFlight(ownerId)) {
                WorldPartition.inFlightAggregates().end(ownerId);
            }
        });
        persistenceBridge.close();
    }

    private void runOffLoop() {
        final List<Runnable> queued = List.copyOf(offLoop);
        offLoop.clear();
        queued.forEach(Runnable::run);
        WorldLoopExtension.passAfter(Duration.ZERO);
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
            assertThat(findItem(objectIdOf(token))).isNull();
        }

        @Test
        void destroyItemsOfTemplates_shouldTakeTheItemsInPortions_andTheRowsAfterTheLastOne() {
            final ItemContainer warehouse = loadClanWarehouse();
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < 15; i++) {
                    warehouse.addItem(ItemProcessType.NONE, item(), null, null);
                }
            });

            final long[] nanos = {0};
            final MassWork previous = MassWork.swap(
                    new MassWork(() -> nanos[0] += Duration.ofSeconds(1).toNanos()));
            try {
                WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));
                runOffLoop();
                assertThat(WorldLoopExtension.callInPass(() -> LiveItems.of(EVENT_ITEM)))
                        .hasSize(5);
                verify(items, never()).deleteByItemIdExcept(anyInt(), anyCollection(), anyCollection());

                WorldLoopExtension.passAfter(Duration.ofMillis(10));
                WorldLoopExtension.passAfter(Duration.ofMillis(10));
            } finally {
                MassWork.swap(previous);
            }
            runOffLoop();

            assertThat(WorldLoopExtension.callInPass(() -> LiveItems.of(EVENT_ITEM)))
                    .isEmpty();
            verify(items).deleteByItemIdExcept(eq(EVENT_ITEM), eq(List.of()), anyCollection());
        }

        @Test
        void destroyItemsOfTemplates_shouldDeleteTheStoredRowsOffTheLoop() {
            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));
            verify(items, never()).deleteByItemIdExcept(anyInt(), anyCollection(), anyCollection());

            runOffLoop();

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldPurgeTheMailOnce_forAllTheTemplates() {
            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM, OTHER_EVENT_ITEM)));
            runOffLoop();
            // One statement over everybody's rows after the other.
            runOffLoop();

            verify(worldMail).purgeItemTemplates(eq(List.of(EVENT_ITEM, OTHER_EVENT_ITEM)), any());
            verify(items).deleteByItemIdExcept(OTHER_EVENT_ITEM, List.of(), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldKeepRowOfLoadedItem_whenNoContainerHoldsIt() {
            final Item inTransit = item();

            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));
            runOffLoop();

            final int inTransitId = objectIdOf(inTransit);
            assertThat(findItem(inTransitId)).isSameAs(inTransit);
            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(inTransitId), Set.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldRemoveItemFromGround_whenItLiesThere() {
            final Item dropped = item();

            final boolean spawnedAfter = WorldLoopExtension.callInPass(() -> {
                World.init();
                final GroundItem ground = GroundItem.lay(dropped, null, 0, 0, 0);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
                return ground.isSpawned();
            });

            assertThat(spawnedAfter).isFalse();
            assertThat(findItem(objectIdOf(dropped))).isNull();
        }

        /** The start of the server: the script of an event that is over comes first, the ground after it. */
        @Test
        void destroyItemsOfTemplates_shouldRemoveItemFromGround_whenItIsLoadedBeforeTheRowsAreDeleted() {
            final Item stored = item();

            final GroundItem ground = WorldLoopExtension.callInPass(() -> {
                World.init();
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
                return GroundItem.lay(stored, null, 0, 0, 0);
            });
            assertThat(WorldLoopExtension.callInPass(ground::isSpawned)).isTrue();
            runOffLoop();

            assertThat(WorldLoopExtension.callInPass(ground::isSpawned)).isFalse();
            assertThat(findItem(objectIdOf(stored))).isNull();
        }

        @Test
        void destroyItemsOfTemplates_shouldKeepTheRowsOfABusyOwner_andHandThemToItsCharacter() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            runOffLoop();

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of(ownerId));
            verify(persistence).applyToCharacter(eq(registry.handleOf(ownerId)), any(), any());
        }

        /** A mail is refused while the statement fails: its sender has the item back by the next try. */
        @Test
        void destroyItemsOfTemplates_shouldDestroyWhatIsInMemoryByThen_whenTheDeleteIsTriedAgain() {
            doThrow(new IllegalStateException("database down"))
                    .doNothing()
                    .when(items)
                    .deleteByItemIdExcept(anyInt(), anyCollection(), anyCollection());
            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));
            runOffLoop();
            final Item returned = item();
            final ItemContainer warehouse = loadClanWarehouse();
            WorldLoopExtension.runInPass(() -> warehouse.addItem(ItemProcessType.NONE, returned, null, null));

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(findItem(objectIdOf(returned))).isNull();
        }

        /** It was claimed just before the purge. */
        @Test
        void destroyItemsOfTemplates_shouldDestroyWhatCameOutOfAMail_onceThePurgeHasEnded() {
            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));
            final ArgumentCaptor<Runnable> purged = ArgumentCaptor.captor();
            verify(worldMail).purgeItemTemplates(eq(List.of(EVENT_ITEM)), purged.capture());
            final Item claimed = item();
            final ItemContainer warehouse = loadClanWarehouse();
            WorldLoopExtension.runInPass(() -> warehouse.addItem(ItemProcessType.NONE, claimed, null, null));

            WorldLoopExtension.runInPass(purged.getValue());

            assertThat(findItem(objectIdOf(claimed))).isNull();
        }

        /** Its next save deletes the row under its version, and would fail without it. */
        @Test
        void destroyItemsOfTemplates_shouldLeaveTheRowsOfAnOwnerInMemory_toItsOwnSave() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind().register(new CastleMercenariesAggregate(ownerId, List.of()));
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            runOffLoop();

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of(ownerId));
            verify(persistence, never()).applyToCharacter(anyInt(), any(), any());
        }

        /** It may be taking the item out of a mail, or get it back when its own mail is refused. */
        @Test
        void destroyItemsOfTemplates_shouldAskAnOwnerInATransaction_onlyWhenThatHasEnded() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            runOffLoop();
            verify(persistence, never()).applyToCharacter(anyInt(), any(), any());
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(ownerId));

            verify(persistence).applyToCharacter(eq(registry.handleOf(ownerId)), any(), any());
        }

        @Test
        void destroyItemsOfTemplates_shouldDeleteAgainOnALoopTimer_keepingTheOwnersBusyThen() {
            doThrow(new IllegalStateException("database down"))
                    .doNothing()
                    .when(items)
                    .deleteByItemIdExcept(anyInt(), anyCollection(), anyCollection());
            WorldLoopExtension.runInPass(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)));
            runOffLoop();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(ownerId));

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            runOffLoop();

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of());
            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of(ownerId));
        }

        @Test
        void destroyItemsOfTemplates_shouldDeleteTheRowsOfAnAbsentOwnerAsItsWrite() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });
            runOffLoop();
            final ArgumentCaptor<Consumer<UUID>> absent = ArgumentCaptor.captor();
            verify(persistence).applyToCharacter(anyInt(), any(), absent.capture());

            absent.getValue().accept(ownerId);

            verify(items).deleteOfOwnerByItemIdExcept(EVENT_ITEM, ownerId, List.of());
        }

        @Test
        void destroyItemsOfTemplates_shouldWriteNoRowOfASettledOwner_whenItIsInTheWorld() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });
            runOffLoop();
            final ArgumentCaptor<Consumer<Player>> inWorld = ArgumentCaptor.captor();
            verify(persistence).applyToCharacter(anyInt(), inWorld.capture(), any());
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(registry.handleOf(ownerId));

            WorldLoopExtension.runInPass(() -> inWorld.getValue().accept(player));

            verify(items, never()).deleteOfOwnerByItemIdExcept(anyInt(), any(), anyCollection());
        }

        @Test
        void destroyItemsOfTemplates_shouldPurgeTheMail_onlyOnceTheTransactionsInFlightEnd() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });
            runOffLoop();

            verify(items).deleteByItemIdExcept(EVENT_ITEM, List.of(), Set.of(ownerId));
            verify(worldMail, never()).purgeItemTemplates(eq(List.of(EVENT_ITEM)), any());
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(ownerId));

            verify(worldMail).purgeItemTemplates(eq(List.of(EVENT_ITEM)), any());
        }

        @Test
        void destroyItemsOfTemplates_shouldLeaveTheRowsOfAWorldAggregate_toTheAggregate() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind().register(new CastleMercenariesAggregate(ownerId, List.of()));
                WorldPartition.inFlightAggregates().tryBegin(ownerId);
                manager.destroyItemsOfTemplates(List.of(EVENT_ITEM));
            });

            runOffLoop();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().end(ownerId);
                WorldPartition.writeBehind().unregister(ownerId);
            });

            verify(persistence, never()).applyToCharacter(anyInt(), any(), any());
        }

        @Test
        void destroyItemsOfTemplates_shouldThrowAndKeepRows_whenCalledOffTheWorldLoop() {
            final Item token = item();

            assertThatThrownBy(() -> manager.destroyItemsOfTemplates(List.of(EVENT_ITEM)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");

            assertThat(findItem(objectIdOf(token))).isSameAs(token);
            verifyNoInteractions(items, worldMail);
        }
    }

    private ItemContainer loadClanWarehouse() {
        final int clanId = registry.allocateTransient();
        // A stored clan's warehouse writes its unheld items, as any holder with a row does.
        when(items.save(any(ItemEntity.class))).thenAnswer(call -> call.getArgument(0));
        when(clans.findAll())
                .thenReturn(List.of(ClanRow.builder()
                        .id(registry.assignId(clanId))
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
                mock(PlayerPersistenceManager.class));
        return WorldLoopExtension.callInPass(() -> {
            table.load();
            return table.getClan(clanId).getWarehouse();
        });
    }

    private static Item findItem(int objectId) {
        return WorldLoopExtension.callInPass(() -> LiveItems.find(objectId));
    }

    private static int objectIdOf(Item object) {
        return WorldLoopExtension.callInPass(object::getObjectId);
    }

    private Item item() {
        final Item item = WorldLoopExtension.callInPass(() -> {
            final Item created = new Item(registry.allocateTransient(), eventTemplate);
            LiveItems.add(created);
            return created;
        });
        spawned.add(item);
        return item;
    }
}
