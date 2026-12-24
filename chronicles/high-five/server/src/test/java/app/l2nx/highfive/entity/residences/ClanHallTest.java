/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import app.l2nx.highfive.util.StatSet;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallTest {
    private static final int HALL = 22;
    private static final int OWNER = 268_435_457;
    private static final long RATE = 86_400_000L;

    private final Clan owner = mock(Clan.class);
    private final Player member = mock(Player.class);

    private final ClanTable clans = mock(ClanTable.class);
    private final CHSiegeManager sieges = mock(CHSiegeManager.class);

    private MockedStatic<ClanTable> clanTable;
    private MockedStatic<CHSiegeManager> siegeManager;

    @BeforeEach
    void bindBridges() {
        when(clans.getClan(OWNER)).thenReturn(owner);
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
        siegeManager = mockStatic(CHSiegeManager.class);
        siegeManager.when(CHSiegeManager::getInstance).thenReturn(sieges);
        new ClanHallTable(
                mock(ClanHallStateRepository.class),
                mock(ClanHallFunctionRepository.class),
                mock(JdbcAggregateOperations.class));
    }

    @AfterEach
    void releaseBridges() {
        clanTable.close();
        siegeManager.close();
    }

    private static StatSet hallOwnedBy(int ownerId) {
        final StatSet set = new StatSet();
        set.set("id", HALL);
        set.set("name", "Moonstone Hall");
        set.set("ownerId", ownerId);
        set.set("lease", 100_000);
        set.set("desc", "Auctionable hall");
        set.set("location", "Gludio");
        set.set("paidUntil", ClockBridgeExtension.WALL_START.toEpochMilli() + RATE);
        set.set("grade", 1);
        set.set("paid", true);
        return set;
    }

    private static Door door(int doorId) {
        final Door door = mock(Door.class);
        when(door.getId()).thenReturn(doorId);
        when(door.getTemplate()).thenReturn(mock(DoorTemplate.class));
        return door;
    }

    @Nested
    class OwnershipCheck {
        private final ClanHall hall =
                WorldLoopExtension.callInPass(() -> new AuctionableHall(hallOwnedBy(0), List.of()));

        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<ClanHall> call) {
            assertThatThrownBy(() -> call.accept(hall))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<ClanHall>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getId (accessor)", ClanHall::getId),
                    Named.of("getName", ClanHall::getName),
                    Named.of("getOwnerId", ClanHall::getOwnerId),
                    Named.of("getDesc", ClanHall::getDesc),
                    Named.of("getLocation", ClanHall::getLocation),
                    Named.of("getZone", ClanHall::getZone),
                    Named.of("isFree", ClanHall::isFree),
                    Named.of("getDoors", ClanHall::getDoors),
                    Named.of("addDoor", h -> h.addDoor(null)),
                    Named.of("getDoor", h -> h.getDoor(1)),
                    Named.of("getFunction", h -> h.getFunction(ClanHall.FUNC_TELEPORT)),
                    Named.of("checkIfInZone", h -> h.checkIfInZone(0, 0, 0)),
                    Named.of("free", ClanHall::free),
                    Named.of("setOwner", h -> h.setOwner(null)),
                    Named.of("openCloseDoor (player)", h -> h.openCloseDoor(null, 1, true)),
                    Named.of("openCloseDoor (id)", h -> h.openCloseDoor(1, true)),
                    Named.of("openCloseDoor (door)", h -> h.openCloseDoor(null, true)),
                    Named.of("openCloseDoors (player)", h -> h.openCloseDoors(null, true)),
                    Named.of("openCloseDoors", h -> h.openCloseDoors(true)),
                    Named.of("banishForeigners", ClanHall::banishForeigners),
                    Named.of("removeFunction", h -> h.removeFunction(ClanHall.FUNC_TELEPORT)),
                    Named.of("updateFunctions", h -> h.updateFunctions(null, 1, 1, 0, RATE, true)),
                    Named.of("getGrade", ClanHall::getGrade),
                    Named.of("getPaidUntil", ClanHall::getPaidUntil),
                    Named.of("getLease", ClanHall::getLease),
                    Named.of("isSiegableHall", ClanHall::isSiegableHall),
                    Named.of("releaseUnloadedOwner", ClanHall::releaseUnloadedOwner),
                    Named.of("functionRows", ClanHall::functionRows));
        }
    }

    @Nested
    class GetDoors {
        @Test
        void getDoors_shouldBeAReadOnlySnapshotInRegistrationOrder() {
            final Door first = door(10);
            final Door second = door(11);

            final List<Door> actual = WorldLoopExtension.callInPass(() -> {
                final ClanHall hall = new AuctionableHall(hallOwnedBy(0), List.of());
                hall.addDoor(first);
                hall.addDoor(second);
                final List<Door> snapshot = hall.getDoors();
                hall.addDoor(door(12));
                return snapshot;
            });

            assertThat(actual).containsExactly(first, second);
            assertThatThrownBy(() -> actual.add(first)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getDoor_shouldFindTheDoorById() {
            final Door wanted = door(11);

            final List<Door> actual = WorldLoopExtension.callInPass(() -> {
                final ClanHall hall = new AuctionableHall(hallOwnedBy(0), List.of());
                hall.addDoor(door(10));
                hall.addDoor(wanted);
                return Arrays.asList(hall.getDoor(11), hall.getDoor(12), hall.getDoor(0));
            });

            assertThat(actual).containsExactly(wanted, null, null);
        }

        @Test
        void openCloseDoors_shouldOpenEveryDoor_whenOpeningOneRegistersAnother() {
            final Door first = door(10);
            final Door second = door(11);
            final Door late = door(12);

            WorldLoopExtension.runInPass(() -> {
                final ClanHall hall = new AuctionableHall(hallOwnedBy(0), List.of());
                doAnswer(_ -> {
                            hall.addDoor(late);
                            return null;
                        })
                        .when(first)
                        .setOpen(true);
                hall.addDoor(first);
                hall.addDoor(second);
                hall.openCloseDoors(true);
            });

            verify(first).setOpen(true);
            verify(second).setOpen(true);
        }
    }

    @Nested
    class Owner {
        @ParameterizedTest(name = "the clan counts hall {0} as its own: taken from it {1} times")
        @CsvSource({HALL + ", 1", HALL + 1 + ", 0"})
        void free_shouldTakeThisHallFromItsClan(int counts, int times) {
            when(owner.getHideoutId()).thenReturn(counts);

            WorldLoopExtension.runInPass(() -> new AuctionableHall(hallOwnedBy(OWNER), List.of()).free());

            verify(owner, times(times)).setHideoutId(0);
        }
    }

    /** A clan could get a second hall at the auction before that was forbidden, and keeps both until it loses one. */
    @Nested
    class TwoHalls {
        private static final int WON_HALL = 34;

        private final Clan clan = new Clan(OWNER, UUID.randomUUID(), "Clan");

        private ClanHallTable table;
        private SiegableHall won;

        @BeforeEach
        void loadBoth() {
            when(clans.getClan(OWNER)).thenReturn(clan);
            table = WorldLoopExtension.callInPass(ClanHallTable::getInstance);
            final ClanHallData data = mock(ClanHallData.class);
            when(data.getClanHalls())
                    .thenReturn(List.of(ClanHallTemplate.builder()
                            .id(HALL)
                            .name("Moonstone Hall")
                            .description("Auctionable hall")
                            .location("Gludio")
                            .lease(100_000)
                            .grade(1)
                            .build()));
            try (MockedStatic<ClanHallData> hallData = mockStatic(ClanHallData.class);
                    MockedStatic<ClanHallAuctionManager> auctions = mockStatic(ClanHallAuctionManager.class)) {
                hallData.when(ClanHallData::getInstance).thenReturn(data);
                auctions.when(ClanHallAuctionManager::getInstance).thenReturn(mock(ClanHallAuctionManager.class));
                WorldLoopExtension.runInPass(() -> {
                    table.load();
                    table.setOwner(HALL, clan);
                    won = new SiegableHall(wonHall(), List.of());
                });
            }
            when(sieges.getConquerableHalls()).thenReturn(Map.of(WON_HALL, won));
            assertThat(hideout()).isEqualTo(WON_HALL);
        }

        // Loaded, it would be saved with whatever the next tests link it to.
        @AfterEach
        void unregisterTheHall() {
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                    .unregister(table.getClanHallById(HALL).getPersistentId()));
        }

        private static StatSet wonHall() {
            final StatSet set = new StatSet();
            set.set("id", WON_HALL);
            set.set("name", "Devastated Castle");
            set.set("ownerId", OWNER);
            set.set("desc", "Siegable hall");
            set.set("location", "Aden");
            set.set("nextSiege", ClockBridgeExtension.WALL_START.toEpochMilli() + 7 * RATE);
            set.set("siegeLength", 3_600_000L);
            set.set("scheduleDays", 14);
            set.set("scheduleMonths", 0);
            set.set("scheduleYears", 0);
            set.set("siegeHour", 20);
            set.set("siegeMinute", 0);
            return set;
        }

        private int hideout() {
            return WorldLoopExtension.callInPass(clan::getHideoutId);
        }

        @Test
        void free_shouldLeaveTheClanItsOtherHall_untilThatIsLostToo() {
            WorldLoopExtension.runInPass(won::free);
            assertThat(hideout()).as("the hall it has bought").isEqualTo(HALL);

            WorldLoopExtension.runInPass(() -> table.setFree(HALL));
            assertThat(hideout()).isZero();
        }

        @Test
        void free_shouldLeaveTheClanTheHallItHasWon_whenItLosesTheOneItHasBought() {
            WorldLoopExtension.runInPass(() -> {
                clan.setHideoutId(HALL);
                table.setFree(HALL);
            });

            assertThat(hideout()).isEqualTo(WON_HALL);
        }
    }

    @Nested
    class Functions {
        @Test
        void updateFunctions_shouldSaveTheHallWithTheFee() {
            try (HeldItems items = new HeldItems()) {
                final Player payer = items.player(80, 20, 1_000);

                final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                    items.hold(payer.getInventory(), items.adena(), 1_000);
                    final ClanHall residence = new AuctionableHall(hallOwnedBy(OWNER), List.of());
                    residence.updateFunctions(payer, ClanHall.FUNC_TELEPORT, 1, 400, RATE, true);
                    return List.of(
                            WorldPartition.writeBehind()
                                    .isLinked(items.registry()
                                            .findId(payer.getObjectId())
                                            .orElseThrow()),
                            WorldPartition.writeBehind().isLinked(residence.getPersistentId()));
                });

                assertThat(actual).containsExactly(true, true);
            }
        }

        @Test
        void free_shouldRemoveEveryFunctionAndItsFee(Loop world) {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final ClanHall hall = new AuctionableHall(hallOwnedBy(OWNER), List.of());
                hall.updateFunctions(member, ClanHall.FUNC_TELEPORT, 1, 0, RATE, true);
                hall.updateFunctions(member, ClanHall.FUNC_RESTORE_HP, 1, 0, RATE, true);
                final int before = world.timers(TimeBase.GAME).size();
                hall.free();
                return Arrays.asList(
                        before - world.timers(TimeBase.GAME).size(),
                        hall.getFunction(ClanHall.FUNC_TELEPORT),
                        hall.getFunction(ClanHall.FUNC_RESTORE_HP),
                        hall.isFree(),
                        hall.functionRows());
            });

            assertThat(actual).containsExactly(2, null, null, true, List.of());
        }
    }

    @Nested
    class Zones {
        private final ClanHallZone first = mock(ClanHallZone.class);
        private final ClanHallZone second = mock(ClanHallZone.class);
        private MockedStatic<ZoneManager> zoneManager;

        // A hall drawn as two polygons, as clan halls 26 to 30 are.
        @BeforeEach
        void bindTwoPolygons() {
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getZonesByResidenceId(HALL, ClanHallZone.class)).thenReturn(List.of(first, second));
            zoneManager = mockStatic(ZoneManager.class);
            zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        }

        @AfterEach
        void releaseZoneManager() {
            zoneManager.close();
        }

        @Test
        void banishForeigners_shouldBanishFromEveryPolygonOfTheHall() {
            WorldLoopExtension.runInPass(() -> new AuctionableHall(hallOwnedBy(OWNER), List.of()).banishForeigners());

            verify(first).banishForeigners(OWNER);
            verify(second).banishForeigners(OWNER);
        }

        @Test
        void checkIfInZone_shouldFindAPointInTheSecondPolygon() {
            when(second.isInsideZone(10, 20, 30)).thenReturn(true);

            final boolean actual = WorldLoopExtension.callInPass(
                    () -> new AuctionableHall(hallOwnedBy(OWNER), List.of()).checkIfInZone(10, 20, 30));

            assertThat(actual).isTrue();
        }
    }

    @Nested
    class SavedWithTheClan {
        private final UUID ownerId = UUID.randomUUID();

        @BeforeEach
        void linkWithTheClan() {
            when(owner.getId()).thenReturn(OWNER);
            when(owner.getPersistentId()).thenReturn(ownerId);
            doCallRealMethod().when(owner).saveWithResidence(any());
        }

        @Test
        void setOwner_shouldLinkTheHallWithTheClanThatTakesIt() {
            assertThat(linkedAfter(0, hall -> hall.setOwner(owner))).isTrue();
        }

        @Test
        void free_shouldLinkTheHallWithTheClanThatLosesIt() {
            assertThat(linkedAfter(OWNER, ClanHall::free)).isTrue();
        }

        @Test
        void setOwner_shouldLinkTheHallToTheMove_whenMadeInsideOne() {
            final UUID other = UUID.randomUUID();

            final boolean actual = linkedAfter(
                    0,
                    hall -> WorldPartition.writeBehind().move(() -> {
                        WorldPartition.writeBehind().join(other);
                        hall.setOwner(owner);
                        assertThat(WorldPartition.writeBehind().isLinked(hall.getPersistentId()))
                                .as("a group of its own")
                                .isFalse();
                    }));

            assertThat(actual).isTrue();
        }

        private boolean linkedAfter(int ownedBy, Consumer<ClanHall> change) {
            return WorldLoopExtension.callInPass(() -> {
                final ClanHall hall = new AuctionableHall(hallOwnedBy(ownedBy), List.of());
                change.accept(hall);
                return WorldPartition.writeBehind().isLinked(hall.getPersistentId())
                        && WorldPartition.writeBehind().isLinked(ownerId);
            });
        }
    }
}
