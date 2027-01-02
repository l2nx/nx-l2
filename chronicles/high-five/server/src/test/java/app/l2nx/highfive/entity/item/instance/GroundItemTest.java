/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.loot.ItemPickedUp;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.siege.MercTicketManager;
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
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GroundItemTest {
    private static final int ITEM_ID = 20_000_003;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final ItemRepository items = mock(ItemRepository.class);
    private final EtcItem template = new EtcItem(new StatSet(Map.of("item_id", ITEM_ID, "name", "x")));
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void createManagers() {
        new IdManager(registry);
        new ItemManager(
                items,
                registry,
                mock(WorldMail.class),
                new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
        bind(MercTicketManager.class, MercTicketManager::getInstance);
        bind(CursedWeaponsManager.class, CursedWeaponsManager::getInstance);
        bind(ItemsOnGroundManager.class, ItemsOnGroundManager::getInstance);
        final MockedStatic<Geo> geo = mockStatic(Geo.class);
        geo.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt())).thenReturn(new Location(0, 0, 0));
        bridges.add(geo);
    }

    @AfterEach
    void releaseManagers() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance) {
        final T manager = mock(type);
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(manager);
        bridges.add(bridge);
    }

    @Nested
    class Lay {
        @Test
        void lay_shouldLeaveTheItemHeldByTheMaster_whenItsPetDropsIt() {
            final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
            final Player master = mock(Player.class);
            when(master.getItemHolding()).thenReturn(holding);
            final Pet pet = mock(Pet.class);
            when(pet.isSummon()).thenReturn(true);
            when(pet.asSummon()).thenReturn(pet);
            when(pet.getOwner()).thenReturn(master);
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                World.init();
                final GroundItem lying = GroundItem.lay(inTheWorld(), pet, 0, 0, 0);
                final List<Object> held = List.of(
                        lying.item().getHolder() == holding, holding.onGround().contains(lying.item()));
                lying.decayMe();
                return held;
            });

            assertThat(actual).containsExactly(true, true);
        }

        @Test
        void lay_shouldBeOneFallForAllWhoAreThere_andWhoComesLaterSeesItLying() {
            final RecordingPort one = new RecordingPort();
            final RecordingPort other = new RecordingPort();
            final RecordingPort late = new RecordingPort();
            final Creature monster = mock(Creature.class);
            when(monster.getObjectId()).thenReturn(7);

            WorldLoopExtension.runInPass(() -> {
                World.init();
                stands(8, one);
                stands(9, other);
                final GroundItem lying = GroundItem.lay(inTheWorld(), monster, 0, 0, 0);
                WorldTestObjects.show(stands(10, late), lying);
                lying.decayMe();
            });

            assertThat(one.events().getFirst())
                    .isInstanceOfSatisfying(
                            GroundItemFell.class,
                            fell -> assertThat(fell.fromHandle()).isEqualTo(7))
                    .isSameAs(other.events().getFirst());
            assertThat(one.events())
                    .filteredOn(GroundItemShown.class::isInstance)
                    .isEmpty();
            assertThat(late.events().getFirst()).isInstanceOf(GroundItemShown.class);
        }

        private Player stands(int handle, RecordingPort port) {
            final Player viewer = WorldTestObjects.player(handle);
            final WorldRegion region = World.regionAt(viewer);
            when(viewer.isSpawned()).thenReturn(true);
            when(viewer.getPort()).thenReturn(port);
            doCallRealMethod().when(viewer).tell(any(ViewEvent.class));
            when(viewer.getWorldRegion()).thenReturn(region);
            region.addVisibleObject(viewer);
            return viewer;
        }
    }

    /** The client knows both by one handle. */
    @Nested
    class Handle {
        @Test
        void lay_shouldLieInTheWorldUnderTheHandleOfTheItem_untilItIsPickedUp() {
            WorldLoopExtension.runInPass(() -> {
                World.init();
                final Item item = inTheWorld();

                final GroundItem ground = GroundItem.lay(item, null, 0, 0, 0);

                assertThat(World.findObject(item.getObjectId())).isSameAs(ground);
                assertThat(LiveItems.find(item.getObjectId())).isSameAs(item);

                ground.pickUp(mock(Creature.class));

                assertThat(World.findObject(item.getObjectId())).isNull();
                assertThat(LiveItems.find(item.getObjectId())).isSameAs(item);
                assertThat(ground.isSpawned()).isFalse();
                LiveItems.remove(item);
            });
        }

        @Test
        void decayMe_shouldLeaveTheItemAlone_whenItHasBeenPickedUp() {
            final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
            WorldLoopExtension.runInPass(() -> {
                World.init();
                final Item item = inTheWorld();
                final GroundItem ground = GroundItem.lay(item, null, 0, 0, 0);
                ground.pickUp(mock(Creature.class));
                item.setHolder(holding);

                assertThat(ground.decayMe()).isFalse();

                assertThat(LiveItems.find(item.getObjectId())).isSameAs(item);
                assertThat(holding.destroyed()).isEmpty();
                LiveItems.remove(item);
            });
        }
    }

    @Nested
    class PickUp {
        @Test
        void pickUp_shouldTellTheScripts_whenAPlayerTakesTheItem() {
            final Player player = mock(Player.class);

            facts(player).verify(() -> DomainEvents.publish(new ItemPickedUp(player, ITEM_ID)));
        }

        @Test
        void pickUp_shouldTellTheScriptsNothing_whenAServitorTakesTheItem() {
            facts(mock(Servitor.class)).verifyNoInteractions();
        }

        private MockedStatic<DomainEvents> facts(Creature picker) {
            final MockedStatic<DomainEvents> facts = mockStatic(DomainEvents.class);
            bridges.add(facts);
            WorldLoopExtension.runInPass(() -> {
                World.init();
                GroundItem.lay(inTheWorld(), null, 0, 0, 0).pickUp(picker);
            });
            return facts;
        }
    }

    @Nested
    class LootOwner {
        @Test
        void lootOwner_shouldBeNobody_whenTheTimeIsOver() {
            final GroundItem ground = WorldLoopExtension.callInPass(() -> {
                World.init();
                final GroundItem laid = GroundItem.lay(inTheWorld(), null, 0, 0, 0);
                laid.leaveToLooter(7, 15_000);
                assertThat(laid.lootOwner()).isEqualTo(7);
                return laid;
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(15));

            assertThat(WorldLoopExtension.callInPass(ground::lootOwner)).isZero();
            WorldLoopExtension.runInPass(ground::decayMe);
        }
    }

    @Nested
    class DecayMe {
        @Test
        void decayMe_shouldForgetTheItemAndGiveItsHandleBack_onlyOnce() {
            WorldLoopExtension.runInPass(() -> {
                World.init();
                final Item item = inTheWorld();
                final int handle = item.getObjectId();
                final UUID id = item.getPersistentId();
                final GroundItem ground = GroundItem.lay(item, null, 0, 0, 0);

                assertThat(ground.decayMe()).isTrue();
                assertThat(ground.decayMe()).isFalse();

                assertThat(World.findObject(handle)).isNull();
                assertThat(LiveItems.find(handle)).isNull();
                assertThat(registry.findHandle(id)).isEmpty();
            });
        }

        @Test
        void decayMe_shouldMarkTheItemDestroyed_whenACharacterHoldsIt() {
            final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
            final GroundItem ground = lying(holding);

            final UUID expected =
                    WorldLoopExtension.callInPass(() -> ground.item().getPersistentId());
            WorldLoopExtension.runInPass(ground::decayMe);

            final Set<UUID> actual = WorldLoopExtension.callInPass(() -> Set.copyOf(holding.destroyed()));
            assertThat(actual).containsExactly(expected);
            verifyNoInteractions(items);
        }

        @Test
        void decayMe_shouldDeleteTheRowUnderItsVersionOffTheLoop_whenNoCharacterHoldsIt() {
            final GroundItem ground = lying(null);

            final UUID expected =
                    WorldLoopExtension.callInPass(() -> ground.item().getPersistentId());
            WorldLoopExtension.runInPass(ground::decayMe);
            WorldLoopExtension.passAfter(Duration.ZERO);

            final long actual =
                    WorldLoopExtension.callInPass(() -> ground.item().getVersion());
            verify(items)
                    .delete(argThat((ItemEntity deleted) -> deleted.id().equals(expected) && (deleted.version() == 2)));
            assertThat(actual).isZero();
        }

        private GroundItem lying(ItemHolding holding) {
            return WorldLoopExtension.callInPass(() -> {
                World.init();
                final Item item = inTheWorld();
                item.setVersion(2);
                final GroundItem ground = GroundItem.lay(item, null, 0, 0, 0);
                item.setHolder(holding);
                return ground;
            });
        }
    }

    private Item inTheWorld() {
        final Item item = new Item(registry.handleOf(EntityIds.next()), template);
        item.setItemLocation(ItemLocation.VOID);
        LiveItems.add(item);
        return item;
    }
}
