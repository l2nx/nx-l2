/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences.function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataAccessResourceFailureException;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AbstractResidenceFunctionTest {
    private static final int TYPE = 3;
    private static final int LEASE = 1_000;
    private static final long RATE = 86_400_000L;
    private static final UUID RESIDENCE = UUID.randomUUID();

    private final HeldItems items = new HeldItems();
    private final ItemContainer warehouse = items.warehouse(mock(Clan.class));

    static final class TestFunction extends AbstractResidenceFunction {
        private final boolean owned;
        private final ItemContainer warehouse;
        int removals;
        boolean failingRemoval;

        TestFunction(boolean owned, ItemContainer warehouse, long endTime, boolean fromWarehouse) {
            super(TYPE, 1, LEASE, RATE, endTime);
            this.owned = owned;
            this.warehouse = warehouse;
            startFee(fromWarehouse);
        }

        @Override
        protected int residenceId() {
            return 9;
        }

        @Override
        protected UUID residenceAggregateId() {
            return RESIDENCE;
        }

        @Override
        protected boolean isOwned() {
            return owned;
        }

        @Override
        protected ItemContainer ownerWarehouse() {
            return warehouse;
        }

        @Override
        protected void removeUnpaid() {
            removals++;
            if (failingRemoval) {
                throw new DataAccessResourceFailureException("delete failed");
            }
        }
    }

    @AfterEach
    void releaseTheItems() {
        WorldLoopExtension.runInPass(items::forgetTheItems);
        items.close();
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<AbstractResidenceFunction> call) {
            final TestFunction function = new TestFunction(false, null, 0, false);

            assertThatThrownBy(() -> call.accept(function))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<AbstractResidenceFunction>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getType (accessor)", AbstractResidenceFunction::getType),
                    Named.of("getLevel", AbstractResidenceFunction::getLevel),
                    Named.of("getLease", AbstractResidenceFunction::getLease),
                    Named.of("getRate", AbstractResidenceFunction::getRate),
                    Named.of("getEndTime", AbstractResidenceFunction::getEndTime),
                    Named.of("change", f -> f.change(2, 2)));
        }
    }

    @Nested
    class StartFee {
        @Test
        void startFee_shouldScheduleTheFee_whenTheResidenceHasAnOwner(Loop world) {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final int base = world.timers(TimeBase.GAME).size();
                new TestFunction(true, warehouse, 0, true);
                return world.timers(TimeBase.GAME).size() - base;
            });

            assertThat(actual).isEqualTo(1);
        }

        @Test
        void startFee_shouldScheduleNoFee_whenTheResidenceHasNoOwner(Loop world) {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final int base = world.timers(TimeBase.GAME).size();
                new TestFunction(false, warehouse, 0, true);
                return world.timers(TimeBase.GAME).size() - base;
            });

            assertThat(actual).isZero();
        }
    }

    @Nested
    class ChargeFee {
        private final long start = ClockBridgeExtension.WALL_START.toEpochMilli();

        @Test
        void chargeFee_shouldTakeTheLeaseAndRenew_whenTheWarehousePays() {
            whenTheWarehousePays();
            final TestFunction function =
                    WorldLoopExtension.callInPass(() -> new TestFunction(true, warehouse, 0, true));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            WorldLoopExtension.passAfter(Duration.ofMillis(RATE));

            verify(warehouse, times(2)).destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            assertThat(endTime(function)).isGreaterThan(start);
            assertThat(function.removals).isZero();
        }

        @Test
        void chargeFee_shouldRenewForFree_whenAnUpgradeRenewsFirst() {
            final TestFunction function =
                    WorldLoopExtension.callInPass(() -> new TestFunction(true, warehouse, -1, true));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(endTime(function)).isGreaterThan(start);
            assertThat(function.removals).isZero();
            verify(warehouse, never()).destroyItemByItemId(any(), anyInt(), anyLong(), any(), any());
        }

        @Test
        void chargeFee_shouldRetryTheCharge_whenTakingTheFeeFailsWithTheAdenaStillHeld() {
            whenTheWarehousePays();
            doThrow(new IllegalStateException("warehouse failed"))
                    .doCallRealMethod()
                    .when(warehouse)
                    .destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            final TestFunction function =
                    WorldLoopExtension.callInPass(() -> new TestFunction(true, warehouse, 0, true));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(endTime(function)).isZero();

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            verify(warehouse, times(2)).destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            assertThat(endTime(function)).isGreaterThan(start);
            assertThat(function.removals).isZero();
        }

        @Test
        void chargeFee_shouldRenewWithoutASecondFee_whenTakingTheFeeFailsAfterTheAdenaLeft() {
            whenTheWarehousePays();
            doAnswer(call -> {
                        call.callRealMethod();
                        throw new IllegalStateException("item log failed");
                    })
                    .when(warehouse)
                    .destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            final TestFunction function =
                    WorldLoopExtension.callInPass(() -> new TestFunction(true, warehouse, 0, true));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            WorldLoopExtension.passAfter(Duration.ofMinutes(5));

            verify(warehouse, times(1)).destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            assertThat(endTime(function)).isGreaterThan(start);
            assertThat(function.removals).isZero();
        }

        @Test
        void chargeFee_shouldRemoveTheFunction_whenTheWarehouseRefusesTheLease() {
            final TestFunction function =
                    WorldLoopExtension.callInPass(() -> new TestFunction(true, warehouse, 0, true));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(function.removals).isEqualTo(1);
            assertThat(endTime(function)).isZero();
        }

        @Test
        void chargeFee_shouldNotRetry_whenRemovingTheUnpaidFunctionFails() {
            final TestFunction function = WorldLoopExtension.callInPass(() -> {
                final TestFunction created = new TestFunction(true, warehouse, 0, true);
                created.failingRemoval = true;
                return created;
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            WorldLoopExtension.passAfter(Duration.ofMillis(RATE));

            assertThat(function.removals).isEqualTo(1);
            verify(warehouse, times(1)).planTake(eq(Inventory.ADENA_ID), eq((long) LEASE), anyBoolean(), any());
        }

        @Test
        void chargeFee_shouldRenewWithoutCharging_whenThePlayerPaidTheFirstActivation() {
            final TestFunction function =
                    WorldLoopExtension.callInPass(() -> new TestFunction(true, warehouse, 0, false));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(endTime(function)).isGreaterThan(start);
            assertThat(function.removals).isZero();
            verify(warehouse, never()).destroyItemByItemId(any(), anyInt(), anyLong(), any(), any());
        }

        @Test
        void chargeFee_shouldCommitTheRenewalWithTheLease_inOneLinkedSave() {
            // The warehouse's side of the move: its rows commit with the residence.
            whenTheWarehousePays();
            doAnswer(call -> {
                        WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                        return call.callRealMethod();
                    })
                    .when(warehouse)
                    .destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            final List<Long> actual = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                final TestFunction function = new TestFunction(true, warehouse, 0, true);
                WorldPartition.writeBehind()
                        .register(residence(List.of(AggregatePart.keyed(
                                "residence_functions",
                                List.of(),
                                () -> List.of(function.getEndTime()),
                                endTime -> TYPE,
                                recording(actual),
                                List::of))));
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(actual).singleElement().isNotEqualTo(0L);
        }

        @Test
        void chargeFee_shouldLeaveTheResidenceUnchanged_whenTakingTheFeeFailsWithTheAdenaStillHeld() {
            whenTheWarehousePays();
            doAnswer(_ -> {
                        WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                        throw new IllegalStateException("warehouse failed");
                    })
                    .when(warehouse)
                    .destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, LEASE, null, null);
            final List<Long> actual = new ArrayList<>();
            final TestFunction function = WorldLoopExtension.callInPass(() -> {
                final TestFunction created = new TestFunction(true, warehouse, 0, true);
                WorldPartition.writeBehind()
                        .register(residence(List.of(AggregatePart.keyed(
                                "residence_functions",
                                List.of(created.getEndTime()),
                                () -> List.of(created.getEndTime()),
                                endTime -> TYPE,
                                recording(actual),
                                List::of))));
                return created;
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(endTime(function)).isZero();
            assertThat(actual).isEmpty();
        }

        private static Aggregate residence(List<AggregatePart<?, ?>> parts) {
            return new Aggregate() {
                @Override
                public UUID id() {
                    return RESIDENCE;
                }

                @Override
                public String type() {
                    return "residence";
                }

                @Override
                public List<AggregatePart<?, ?>> parts() {
                    return parts;
                }
            };
        }

        private static PartWriter<Long> recording(List<Long> written) {
            return new PartWriter<>() {
                @Override
                public List<Long> insert(List<Long> rows) {
                    written.addAll(rows);
                    return rows;
                }

                @Override
                public List<Long> update(List<Long> rows) {
                    written.addAll(rows);
                    return rows;
                }

                @Override
                public void delete(Collection<Long> rows) {}
            };
        }

        private long endTime(TestFunction function) {
            return WorldLoopExtension.callInPass(function::getEndTime);
        }

        private void whenTheWarehousePays() {
            WorldLoopExtension.runInPass(
                    () -> items.hold(warehouse, items.template(Inventory.ADENA_ID, "is_stackable", true), 5_000));
        }
    }
}
