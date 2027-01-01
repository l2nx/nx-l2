/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clan.ClanSettings;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.SiegeScheduleData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.model.CastleDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.CastleState;
import app.l2nx.highfive.siege.SiegeManager;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
@ResourceLock("GameSettings.CLAN")
class CastleTest {
    private static final int CASTLE_ID = 3;
    private static final int OTHER_CASTLE_ID = 4;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID ownerClanId = EntityIds.next();
    private final int ownerClan = registry.handleOf(ownerClanId);
    private final CastleManager castles = mock(CastleManager.class);
    private final SiegeManager sieges = mock(SiegeManager.class);
    private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final CastleData castleData = mock(CastleData.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void bindSingletons() {
        final SkillTreeData skillTree = mock(SkillTreeData.class);
        when(skillTree.getAvailableResidentialSkills(anyInt())).thenReturn(List.of());
        when(castleData.getCastle(CASTLE_ID))
                .thenReturn(CastleTemplate.builder().id(CASTLE_ID).name("Giran").build());
        when(castleData.getCastle(OTHER_CASTLE_ID))
                .thenReturn(CastleTemplate.builder()
                        .id(OTHER_CASTLE_ID)
                        .name("Oren")
                        .build());
        new IdManager(registry);

        bind(SkillTreeData.class, SkillTreeData::getInstance, skillTree);
        bind(CastleData.class, CastleData::getInstance, castleData);
        bind(CastleManager.class, CastleManager::getInstance, castles);
        bind(ZoneManager.class, ZoneManager::getInstance, mock(ZoneManager.class));
        bind(CastleManorManager.class, CastleManorManager::getInstance, manor);
        bind(SiegeManager.class, SiegeManager::getInstance, sieges);
        bind(SiegeScheduleData.class, SiegeScheduleData::getInstance, mock(SiegeScheduleData.class));
        bind(TerritoryWarManager.class, TerritoryWarManager::getInstance, territories);
        bind(ClanTable.class, ClanTable::getInstance, clans);
    }

    @AfterEach
    void releaseSingletons() {
        bridges.forEach(MockedStatic::close);
    }

    private StoredCastle owned(int castleId, UUID owner) {
        return StoredCastle.builder()
                .state(CastleState.builder()
                        .castleId(castleId)
                        .ownerClanId(owner)
                        .registrationOver(true)
                        .build())
                .functions(List.of())
                .doorUpgrades(List.of())
                .build();
    }

    private Castle castle() {
        return new Castle(CASTLE_ID, owned(CASTLE_ID, ownerClanId));
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @Nested
    class Functions {
        private final Player player = mock(Player.class);

        @Test
        void updateFunctions_shouldSaveTheCastleWithTheFee() {
            try (HeldItems items = new HeldItems()) {
                final Player payer = items.player(80, 20, 1_000);

                final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                    items.hold(payer.getInventory(), items.adena(), 1_000);
                    final Castle residence = castle();
                    residence.updateFunctions(payer, Castle.FUNC_TELEPORT, 1, 400, 86_400_000L, true);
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
        void removeOwner_shouldRemoveEveryFunctionAndItsFee(Loop world) {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.updateFunctions(player, Castle.FUNC_TELEPORT, 1, 0, 86_400_000L, true);
                castle.updateFunctions(player, Castle.FUNC_RESTORE_HP, 1, 0, 86_400_000L, true);
                final int before = world.timers(TimeBase.GAME).size();
                castle.removeOwner(null);
                return Arrays.asList(
                        before - world.timers(TimeBase.GAME).size(),
                        castle.getFunction(Castle.FUNC_TELEPORT),
                        castle.getFunction(Castle.FUNC_RESTORE_HP),
                        castle.functionRows());
            });

            assertThat(actual).containsExactly(2, null, null, List.of());
        }
    }

    @Nested
    class Treasury {
        private static final long MAX_ADENA = 1_000;

        private final ChangedSetting<ItemSettings> maxAdena =
                ChangedSetting.of(GameSettings.ITEM, "max-adena=" + MAX_ADENA);

        @BeforeEach
        void limitAdena() {}

        @AfterEach
        void restoreLimit() {
            maxAdena.close();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("badValues")
        void change_shouldThrow_whenTheValueIsOutOfItsRange(Consumer<Castle> change) {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> change.accept(castle())))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        static Stream<Named<Consumer<Castle>>> badValues() {
            return Stream.of(
                    Named.of("negative deposit", c -> c.deposit(-1)),
                    Named.of("negative withdrawal", c -> c.withdraw(-1)),
                    Named.of("negative tax deposit", c -> c.depositTax(-1)),
                    Named.of("tax below 0", c -> c.setTaxPercent(-1)),
                    Named.of("tax above 100", c -> c.setTaxPercent(101)));
        }

        @Test
        void deposit_shouldCutAtTheAdenaLimit() {
            final long actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.deposit(900);
                castle.deposit(200);
                return castle.getTreasury();
            });

            assertThat(actual).isEqualTo(MAX_ADENA);
        }

        @Test
        void withdraw_shouldTakeTheAmount_whenTheTreasuryHoldsIt() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.deposit(100);
                return List.of(castle.withdraw(40), castle.getTreasury());
            });

            assertThat(actual).containsExactly(true, 60L);
        }

        @Test
        void withdraw_shouldTakeNothing_whenTheTreasuryIsShort() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.deposit(100);
                return List.of(castle.withdraw(101), castle.getTreasury());
            });

            assertThat(actual).containsExactly(false, 100L);
        }

        @Test
        void treasury_shouldTakeAndPayNothing_whenTheCastleHasNoOwner() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = new Castle(CASTLE_ID, owned(CASTLE_ID, null));
                castle.deposit(100);
                return List.of(castle.withdraw(0), castle.getTreasury());
            });

            assertThat(actual).containsExactly(false, 0L);
        }

        @ParameterizedTest(name = "{0} shares with {1}")
        @CsvSource({"Giran, aden", "Goddard, rune"})
        void depositTax_shouldShareWithTheCastleAbove(String name, String above) {
            when(castleData.getCastle(CASTLE_ID))
                    .thenReturn(
                            CastleTemplate.builder().id(CASTLE_ID).name(name).build());
            final Castle taxing = mock(Castle.class);
            when(taxing.getTaxRate()).thenReturn(0.2);
            when(taxing.getOwnerId()).thenReturn(ownerClan);
            when(castles.getCastle(above)).thenReturn(taxing);

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.depositTax(100);
                return castle.getTreasury();
            });

            assertThat(actual).isEqualTo(80);
            verify(taxing).depositTax(20);
        }
    }

    @Nested
    class SiegeDate {
        @Test
        void getSiegeDate_shouldHandOutACopy() {
            final long siegeAt =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.setSiegeDate(siegeAt);
                castle.getSiegeDate().setTimeInMillis(0);
                return castle.getSiegeDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(siegeAt);
        }

        @Test
        void setSiegeDate_shouldReplaceTheDateTheSiegeReads() {
            final long siegeAt =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.setSiegeDate(siegeAt);
                return castle.getSiege().getSiegeDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(siegeAt);
        }

        @Test
        void getTimeRegistrationOverDate_shouldHandOutACopy() {
            final long registrationEnd =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.setTimeRegistrationOverDate(registrationEnd);
                castle.getTimeRegistrationOverDate().setTimeInMillis(0);
                return castle.getTimeRegistrationOverDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(registrationEnd);
        }

        @Test
        void setTimeRegistrationOverDate_shouldReplaceTheDate() {
            final long registrationEnd =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.setTimeRegistrationOverDate(registrationEnd);
                return castle.getTimeRegistrationOverDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(registrationEnd);
        }
    }

    @Nested
    class RemoveOwner {
        private final Clan owner = mock(Clan.class);

        @Test
        void removeOwner_shouldClearTerritoryOwner_whenCastleHasTerritory() {
            final TerritoryWarManager.Territory territory = mock(TerritoryWarManager.Territory.class);
            when(territories.getTerritory(CASTLE_ID)).thenReturn(territory);
            final int actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.removeOwner(owner);
                return castle.getOwnerId();
            });

            assertThat(actual).isZero();
            verify(territory).setOwnerClan(null);
        }

        @Test
        void removeOwner_shouldStoreNoOwner_whenCastleHasNoTerritory() {
            final UUID actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.removeOwner(owner);
                return castle.stateRows().getFirst().ownerClanId();
            });

            assertThat(actual).isNull();
        }
    }

    @Nested
    class UpdateClansReputation {
        private static final int BEFORE = 268_435_457;
        private static final int NOW = 268_435_458;
        private static final int REPUTATION = 10_000;

        private ChangedSetting<ClanSettings> points;

        @BeforeEach
        void configurePoints() {
            points = ChangedSetting.of(GameSettings.CLAN);
        }

        @AfterEach
        void restorePoints() {
            points.close();
        }

        /** The castle has changed hands before the siege, which has to make no difference. */
        @ParameterizedTest(name = "held by {0} before the siege, by {1} after it")
        @CsvSource({
            "BEFORE, NOW, -3000, 1500",
            "NOW, NOW, 0, 750",
            "NONE, NOW, 0, 1500",
            "DISSOLVED, NOW, 0, 1500",
            "BEFORE, NONE, -3000, 0"
        })
        void updateClansReputation_shouldCompareTheOwnersBeforeAndAfterTheSiege(
                String before, String after, int expectedBefore, int expectedNow) {
            final Clan earlier = clan(ownerClan);
            final Clan loser = clan(BEFORE);
            final Clan holder = clan(NOW);
            when(territories.getTerritory(CASTLE_ID)).thenReturn(mock(TerritoryWarManager.Territory.class));

            WorldLoopExtension.runInPass(() -> {
                final Castle castle = castle();
                castle.setOwner(earlier);
                castle.setOwner(loser);
                castle.setOwner(after.equals("NOW") ? holder : null);
                castle.updateClansReputation(idOf(before));
            });

            assertThat(List.of(change(earlier), change(loser), change(holder)))
                    .containsExactly(0, expectedBefore, expectedNow);
        }

        private static int idOf(String name) {
            return switch (name) {
                case "BEFORE" -> BEFORE;
                case "NOW" -> NOW;
                case "DISSOLVED" -> 268_435_459;
                default -> 0;
            };
        }

        private Clan clan(int id) {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(id);
            when(clan.getReputationScore()).thenReturn(REPUTATION);
            when(clans.getClan(id)).thenReturn(clan);
            return clan;
        }

        private static int change(Clan clan) {
            return mockingDetails(clan).getInvocations().stream()
                    .mapToInt(call -> switch (call.getMethod().getName()) {
                        case "addReputationScore" -> call.<Integer>getArgument(0);
                        case "takeReputationScore" -> -call.<Integer>getArgument(0);
                        default -> 0;
                    })
                    .sum();
        }
    }

    @Nested
    class StateRows {
        @Test
        void stateRows_shouldHoldTheInitialState_whenNoStateIsStored() {
            final StoredCastle none = StoredCastle.builder()
                    .functions(List.of())
                    .doorUpgrades(List.of())
                    .build();

            final List<CastleState> actual =
                    WorldLoopExtension.callInPass(() -> new Castle(CASTLE_ID, none).stateRows());

            assertThat(actual)
                    .containsExactly(CastleState.builder()
                            .castleId(CASTLE_ID)
                            .registrationOver(true)
                            .build());
        }

        @Test
        void stateRows_shouldHoldTheOwnerAndTheScheduleAsMemoryHoldsThem() {
            when(clans.findPersistentId(ownerClan)).thenReturn(Optional.of(ownerClanId));
            final long siegeAt =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final CastleState actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.setSiegeDate(siegeAt);
                castle.setManorPeriodStartedAt(ClockBridgeExtension.WALL_START);
                castle.setTimeRegistrationOverDate(0);
                castle.setTimeRegistrationOver(false);
                return castle.stateRows().getFirst();
            });

            assertThat(actual)
                    .isEqualTo(CastleState.builder()
                            .castleId(CASTLE_ID)
                            .ownerClanId(ownerClanId)
                            .siegeAt(ClockBridgeExtension.WALL_START.plusSeconds(86_400))
                            .registrationOver(false)
                            .manorPeriodStartedAt(ClockBridgeExtension.WALL_START)
                            .build());
        }
    }

    @Nested
    class DoorUpgrades {
        @Test
        void setDoorUpgrade_shouldGiveTheDoorARow() {
            final Door door = StandIns.withVitals(mock(Door.class));
            final DoorData doorData = mock(DoorData.class);
            when(doorData.getDoor(7)).thenReturn(door);
            bind(DoorData.class, DoorData::getInstance, doorData);

            final List<CastleDoorUpgrade> actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                castle.setDoorUpgrade(7, 3);
                return castle.doorUpgradeRows();
            });

            assertThat(actual)
                    .containsExactly(CastleDoorUpgrade.builder()
                            .doorId(7)
                            .castleId(CASTLE_ID)
                            .hpRatio(3)
                            .build());
        }
    }

    @Nested
    class Gates {
        private final Door gate = StandIns.withVitals(mock(Door.class));

        @BeforeEach
        void bindTheGate() {
            final Castle itsCastle = mock(Castle.class);
            when(itsCastle.getResidenceId()).thenReturn(CASTLE_ID);
            when(gate.getCastle()).thenReturn(itsCastle);
            when(gate.getMaxHp()).thenReturn(900);
            final DoorData doorData = mock(DoorData.class);
            when(doorData.getDoors()).thenReturn(List.of(gate));
            bind(DoorData.class, DoorData::getInstance, doorData);
        }

        @Test
        void spawnDoor_shouldRepairEveryGate_forTheNextSiege() {
            WorldLoopExtension.runInPass(() -> {
                final Castle castle = castle();
                castle.activateInstance();
                castle.spawnDoor();
            });

            verify(gate).repair();
        }

        @Test
        void spawnDoor_shouldPutUpOnlyBrokenGates_withHalfOfTheirHp_inTheMiddleOfASiege() {
            WorldLoopExtension.runInPass(() -> {
                final Castle castle = castle();
                castle.activateInstance();
                castle.spawnDoor(true);
            });

            verify(gate).rebuild(450);
            verify(gate, never()).repair();
        }
    }

    @Nested
    class JoinMove {
        private final TowerSpawn tower = mock(TowerSpawn.class);

        @BeforeEach
        void bindUpgradables() {
            final Door door = StandIns.withVitals(mock(Door.class));
            final DoorData doorData = mock(DoorData.class);
            when(doorData.getDoor(7)).thenReturn(door);
            bind(DoorData.class, DoorData::getInstance, doorData);
            when(sieges.getFlameTowers(CASTLE_ID)).thenReturn(List.of(tower));
        }

        /** The change the move pays for, and the aggregate that holds its state. */
        record Change(Consumer<Castle> change, Function<Castle, UUID> holder) {}

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void change_shouldLinkItsAggregateToTheMove_whenMadeInsideOne(Change change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    change.change().accept(castle);
                });
                return WorldPartition.writeBehind().isLinked(change.holder().apply(castle));
            });

            assertThat(actual).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void change_shouldLeaveItsAggregateToItsWindow_whenMadeOutsideAMove(Change change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Castle castle = castle();
                change.change().accept(castle);
                return WorldPartition.writeBehind().isLinked(change.holder().apply(castle));
            });

            assertThat(actual).isFalse();
        }

        static Stream<Named<Change>> changes() {
            final Function<Castle, UUID> castleItself = Castle::getPersistentId;
            final Function<Castle, UUID> siege = c -> AggregateIds.named(CastleSiegeAggregate.TYPE, CASTLE_ID);
            return Stream.of(
                    Named.of("deposit", new Change(c -> c.deposit(100), castleItself)),
                    Named.of("setTicketBuyCount", new Change(c -> c.setTicketBuyCount(1), castleItself)),
                    Named.of("withdraw", new Change(c -> c.withdraw(0), castleItself)),
                    Named.of(
                            "setManorPeriodStartedAt",
                            new Change(c -> c.setManorPeriodStartedAt(ClockBridgeExtension.WALL_START), castleItself)),
                    Named.of("setDoorUpgrade", new Change(c -> c.setDoorUpgrade(7, 3), castleItself)),
                    Named.of("setTrapUpgrade", new Change(c -> c.setTrapUpgrade(0, 2), siege)));
        }
    }

    @Nested
    class SetOwner {
        @Test
        void setOwner_shouldRemoveTheCircletsOfTheOwnerThatLosesTheCastle_atTheSecondChangeOfOwnerToo() {
            final Clan first = clan(ownerClan);
            final Clan second = clan(registry.handleOf(EntityIds.next()));
            final Clan third = clan(registry.handleOf(EntityIds.next()));
            when(territories.getTerritory(CASTLE_ID)).thenReturn(mock(TerritoryWarManager.Territory.class));
            final ChangedSetting<ClanSettings> removeCirclets =
                    ChangedSetting.of(GameSettings.CLAN, "takes-circlets-back=true");
            try {
                WorldLoopExtension.runInPass(() -> {
                    final Castle castle = castle();
                    castle.setOwner(second);
                    castle.setOwner(third);
                });
            } finally {
                removeCirclets.close();
            }

            verify(castles).removeCirclet(first, CASTLE_ID);
            verify(castles).removeCirclet(second, CASTLE_ID);
        }

        @Test
        void setOwner_shouldClearTheNextManorPlanOnly_whenAnotherClanTakesTheCastle() {
            final Clan winner = clan(registry.handleOf(EntityIds.next()));
            when(territories.getTerritory(CASTLE_ID)).thenReturn(mock(TerritoryWarManager.Territory.class));

            WorldLoopExtension.runInPass(() -> castle().setOwner(winner));

            verify(manor).clearNextPlan(CASTLE_ID);
            verify(manor, never()).resetManorData(anyInt());
        }

        @Test
        void setOwner_shouldKeepTheNextManorPlan_whenTheOwnerDefendedTheCastle() {
            final Clan owner = clan(ownerClan);
            when(territories.getTerritory(CASTLE_ID)).thenReturn(mock(TerritoryWarManager.Territory.class));

            WorldLoopExtension.runInPass(() -> castle().setOwner(owner));

            verify(manor, never()).clearNextPlan(anyInt());
        }

        private Clan clan(int handle) {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(handle);
            when(clans.getClan(handle)).thenReturn(clan);
            return clan;
        }

        @Test
        void setOwner_shouldReleaseTheCastleTheClanHeldInOneSave_whenTheClanOwnsAnother() {
            final UUID winnerId = EntityIds.next();
            final Clan winner = mock(Clan.class);
            when(winner.getId()).thenReturn(registry.handleOf(winnerId));
            when(winner.getPersistentId()).thenReturn(winnerId);
            doCallRealMethod().when(winner).saveWithResidence(any());
            when(clans.getClan(winner.getId())).thenReturn(winner);
            when(territories.getTerritory(CASTLE_ID)).thenReturn(mock(TerritoryWarManager.Territory.class));

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Castle held = new Castle(OTHER_CASTLE_ID, owned(OTHER_CASTLE_ID, winnerId));
                when(castles.getCastleByOwner(winner)).thenReturn(held);
                final Castle castle = castle();
                castle.setOwner(winner);
                return List.of(
                        held.getOwnerId(),
                        WorldPartition.writeBehind().isLinked(held.getPersistentId()),
                        WorldPartition.writeBehind().isLinked(castle.getPersistentId()));
            });

            assertThat(actual).containsExactly(0, true, true);
        }

        @Test
        void setOwner_shouldTakeTheOwnerAndTheFunctionsOfTheCastleTheClanHeld_whenTheClanOwnsAnother() {
            final UUID winnerId = EntityIds.next();
            final Clan winner = clan(registry.handleOf(winnerId));
            doAnswer(call -> when(winner.getCastleId()).thenReturn(call.getArgument(0)))
                    .when(winner)
                    .setCastleId(anyInt());
            final TerritoryWarManager.Territory won = mock(TerritoryWarManager.Territory.class);
            final TerritoryWarManager.Territory given = mock(TerritoryWarManager.Territory.class);
            when(territories.getTerritory(CASTLE_ID)).thenReturn(won);
            when(territories.getTerritory(OTHER_CASTLE_ID)).thenReturn(given);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Castle held = new Castle(OTHER_CASTLE_ID, owned(OTHER_CASTLE_ID, winnerId));
                held.updateFunctions(mock(Player.class), Castle.FUNC_TELEPORT, 1, 0, 86_400_000L, true);
                when(castles.getCastleByOwner(winner)).thenReturn(held);
                final Castle castle = castle();
                castle.setOwner(winner);
                return List.of(held.functionRows(), castle.getOwnerId(), winner.getCastleId());
            });

            assertThat(actual).containsExactly(List.of(), winner.getId(), CASTLE_ID);
            verify(given).setOwnerClan(null);
            verify(won).setOwnerClan(winner);
        }
    }
}
