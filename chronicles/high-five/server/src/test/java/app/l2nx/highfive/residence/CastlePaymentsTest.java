/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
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
import org.mockito.stubbing.Answer;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
@ResourceLock("GameSettings.SEVEN_SIGNS")
class CastlePaymentsTest {
    private static final int GATE = 19210001;
    private static final int OTHER_WING = 19210002;
    private static final int CERTIFICATE = 6388;
    private static final long INNER_GATE_PRICE = 750_000;

    private final HeldItems held = new HeldItems();
    private final EtcItem adenaItem = held.adena();
    private final Player lord = held.player(80, 20, 1_000);
    private final Castle castle = mock(Castle.class);
    private final SevenSigns sevenSigns = mock(SevenSigns.class);
    private final CastlePayments payments = new CastlePayments(new Items(), sevenSigns);
    private final List<String> steps = new ArrayList<>();

    @BeforeEach
    void lordOfACastle() {
        held.template(CERTIFICATE, "is_stackable", true);
        when(castle.getOwnerId()).thenReturn(7);
        when(lord.getAdena()).thenAnswer(_ -> lord.getInventory().getAdena());
        doAnswer(step("player paid", null)).when(lord).tell(any(MessageShown.class));
    }

    @AfterEach
    void close() {
        held.close();
    }

    private Answer<Object> step(String what, Object answer) {
        return _ -> {
            steps.add(what + (WorldPartition.writeBehind().isMoving() ? " in a move" : " alone"));
            return answer;
        };
    }

    private void purse(long adena) {
        WorldLoopExtension.runInPass(() -> held.hold(lord.getInventory(), adenaItem, adena));
    }

    /** The purse claims more than the bag holds: the check passes and the take fails. */
    private void nothingCanBeTaken() {
        doReturn(Long.MAX_VALUE).when(lord).getAdena();
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> lord.getInventory().getInventoryItemCount(itemId, -1));
    }

    private static boolean inPass(BooleanSupplier work) {
        return WorldLoopExtension.<Boolean>callInPass(work::getAsBoolean);
    }

    @Nested
    class PriceOf {
        @ParameterizedTest(name = "{1} of level {2} while {0} holds the Seal of Strife: {3}")
        @CsvSource({
            SevenSigns.CABAL_NULL + ", TRAP, 2, 4000000",
            SevenSigns.CABAL_DUSK + ", TRAP, 2, 12000000",
            SevenSigns.CABAL_DAWN + ", TRAP, 2, 3200000",
            SevenSigns.CABAL_NULL + ", OUTER_DOOR, 5, 5000000",
            SevenSigns.CABAL_DAWN + ", INNER_DOOR, 3, 720000",
            SevenSigns.CABAL_DUSK + ", WALL, 5, 6000000"
        })
        void priceOf_shouldBeWhatTheHolderOfTheSealMakesOfIt(int cabal, CastlePart part, int level, long expected) {
            when(sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE)).thenReturn(cabal);

            assertThat(payments.priceOf(part, level)).isEqualTo(expected);
        }
    }

    @Nested
    class Reinforce {
        @BeforeEach
        void recordTheWork() {
            doAnswer(step("door raised", null)).when(castle).setDoorUpgrade(anyInt(), anyInt());
        }

        private boolean reinforce() {
            return inPass(() -> payments.reinforce(lord, castle, CastlePart.INNER_DOOR, 2, List.of(GATE, OTHER_WING)));
        }

        @Test
        void reinforce_shouldTakeThePriceAndRaiseEachDoor_inOneMove() {
            purse(INNER_GATE_PRICE);

            assertThat(reinforce()).isTrue();

            assertThat(count(Inventory.ADENA_ID)).isZero();
            verify(castle).setDoorUpgrade(GATE, 2);
            verify(castle).setDoorUpgrade(OTHER_WING, 2);
            assertThat(steps)
                    .containsExactly("player paid in a move", "door raised in a move", "door raised in a move");
        }

        @Test
        void reinforce_shouldDoNothing_whenOneAdenaIsMissing() {
            purse(INNER_GATE_PRICE - 1);

            assertThat(reinforce()).isFalse();

            assertThat(count(Inventory.ADENA_ID)).isEqualTo(INNER_GATE_PRICE - 1);
            assertThat(steps).isEmpty();
        }

        @Test
        void reinforce_shouldLeaveTheDoors_whenTheAdenaWasNotTaken() {
            nothingCanBeTaken();

            assertThat(reinforce()).isTrue();

            assertThat(steps).isEmpty();
        }
    }

    @Nested
    class LayTrap {
        @ParameterizedTest(name = "{0} adena: {1}")
        @CsvSource({"3999999, false", "4000000, true"})
        void layTrap_shouldTakeThePriceAndRaiseTheTrap_whenTheLordHasIt(long adena, boolean expected) {
            doAnswer(step("trap raised", null)).when(castle).setTrapUpgrade(1, 2);
            purse(adena);

            assertThat(inPass(() -> payments.layTrap(lord, castle, 1, 2))).isEqualTo(expected);

            assertThat(count(Inventory.ADENA_ID)).isEqualTo(expected ? 0 : adena);
            assertThat(steps)
                    .isEqualTo(expected ? List.of("player paid in a move", "trap raised in a move") : List.of());
        }

        @Test
        void layTrap_shouldLeaveTheTrap_whenTheAdenaWasNotTaken() {
            nothingCanBeTaken();

            assertThat(inPass(() -> payments.layTrap(lord, castle, 1, 2))).isTrue();

            verify(castle, never()).setTrapUpgrade(anyInt(), anyInt());
        }
    }

    @Nested
    class Deposit {
        private final long limit = GameSettings.ITEM.get().maxAdena();

        @BeforeEach
        void recordTheVault() {
            doAnswer(step("vault filled", null)).when(castle).deposit(anyLong());
        }

        private void deposit(long amount) {
            WorldLoopExtension.runInPass(() -> payments.deposit(lord, castle, amount));
        }

        @Test
        void deposit_shouldTakeTheAdenaAndFillTheVault_inOneMove() {
            when(castle.getTreasury()).thenReturn(limit - 500);
            purse(500);

            deposit(500);

            assertThat(count(Inventory.ADENA_ID)).isZero();
            verify(castle).deposit(500);
            assertThat(steps).containsExactly("player paid in a move", "vault filled in a move");
        }

        @ParameterizedTest(name = "{0} adena with {1} in the purse and room for {2}: {3}")
        @CsvSource({
            "501, 1000, 500, YOU_HAVE_EXCEEDED_THE_STORAGE_CAPACITY_OF_THE_CASTLE_S_VAULT",
            "501, 100, 500, YOU_HAVE_EXCEEDED_THE_STORAGE_CAPACITY_OF_THE_CASTLE_S_VAULT",
            "101, 100, 500, YOU_DO_NOT_HAVE_ENOUGH_ADENA"
        })
        void deposit_shouldSayWhyItTakesNothing(long amount, long adena, long room, MessageKey expected) {
            when(castle.getTreasury()).thenReturn(limit - room);
            purse(adena);

            deposit(amount);

            verify(lord).tell(expected);
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(adena);
            assertThat(steps).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(longs = {0, -500})
        void deposit_shouldDoNothing_forNoAmount(long amount) {
            purse(1_000);

            deposit(amount);

            verify(lord, never()).tell(any(MessageKey.class));
            assertThat(steps).isEmpty();
        }

        @Test
        void deposit_shouldTakeNothing_whenTheCastleHasNoOwner() {
            when(castle.getOwnerId()).thenReturn(0);
            purse(1_000);

            deposit(500);

            assertThat(count(Inventory.ADENA_ID)).isEqualTo(1_000);
            assertThat(steps).isEmpty();
        }

        @Test
        void deposit_shouldLeaveTheVault_whenTheAdenaWasNotTaken() {
            nothingCanBeTaken();

            deposit(500);

            verify(castle, never()).deposit(anyLong());
        }
    }

    @Nested
    class Withdraw {
        private boolean withdraw(long amount) {
            return inPass(() -> payments.withdraw(lord, castle, amount));
        }

        @Test
        void withdraw_shouldTakeFromTheVaultAndGiveTheAdena_inOneMove() {
            when(castle.getTreasury()).thenReturn(200L);
            when(castle.withdraw(200)).thenAnswer(step("vault paid", true));
            final ClientPort port = lord.getPort();
            doAnswer(step("adena given", null)).when(port).emit(any(MessageShown.class));

            assertThat(withdraw(200)).isTrue();

            assertThat(count(Inventory.ADENA_ID)).isEqualTo(200);
            assertThat(steps).containsExactly("vault paid in a move", "adena given in a move");
        }

        @Test
        void withdraw_shouldGiveNothing_whenTheVaultDidNotPay() {
            when(castle.getTreasury()).thenReturn(200L);

            assertThat(withdraw(200)).isTrue();

            verify(castle).withdraw(200);
            assertThat(count(Inventory.ADENA_ID)).isZero();
        }

        @Test
        void withdraw_shouldBeRefused_whenTheVaultHoldsLess() {
            when(castle.getTreasury()).thenReturn(199L);

            assertThat(withdraw(200)).isFalse();

            verify(castle, never()).withdraw(anyLong());
        }

        @ParameterizedTest
        @ValueSource(longs = {0, -500})
        void withdraw_shouldDoNothing_forNoAmount(long amount) {
            assertThat(withdraw(amount)).isTrue();

            verify(castle, never()).withdraw(anyLong());
        }

        @ParameterizedTest(name = "{0} adena with room for 100")
        @CsvSource({"100, true", "101, false"})
        void withdraw_shouldGiveNoMoreThanThePurseHolds(long amount, boolean given) {
            final long full = GameSettings.ITEM.get().maxAdena() - 100;
            purse(full);
            when(castle.getTreasury()).thenReturn(1_000L);
            when(castle.withdraw(amount)).thenReturn(true);

            assertThat(withdraw(amount)).isTrue();

            assertThat(count(Inventory.ADENA_ID)).isEqualTo(given ? full + amount : full);
            verify(castle, given ? times(1) : never()).withdraw(amount);
            verify(lord, given ? never() : times(1)).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        }
    }

    @Nested
    class Rent {
        @ParameterizedTest(name = "function {0}, level {1}: {2} adena")
        @CsvSource({
            Castle.FUNC_TELEPORT + ", 2, 10000",
            Castle.FUNC_RESTORE_HP + ", 300, 12000",
            Castle.FUNC_RESTORE_MP + ", 50, 65000",
            Castle.FUNC_RESTORE_EXP + ", 45, 63000",
            Castle.FUNC_SUPPORT + ", 8, 120000"
        })
        void termsOf_shouldBeThoseOfTheFunction_forAWeek(int function, int level, int fee) {
            final RentTerms actual = payments.termsOf(function);

            assertThat(actual.feeOf(level)).isEqualTo(fee);
            assertThat(actual.days()).isEqualTo(7);
        }

        @ParameterizedTest(name = "rented already: {0}, paid: {1}")
        @CsvSource({"false, true", "true, true", "false, false"})
        void rent_shouldAskForTheFeeOfTheLevel_andTellWhetherItWasPaid(boolean rented, boolean paid) {
            final long week = Duration.ofDays(7).toMillis();
            when(castle.getFunction(Castle.FUNC_RESTORE_MP))
                    .thenReturn(rented ? mock(Castle.CastleFunction.class) : null);
            when(castle.updateFunctions(lord, Castle.FUNC_RESTORE_MP, 50, 65_000, week, !rented))
                    .thenReturn(paid);

            assertThat(inPass(() -> payments.rent(lord, castle, Castle.FUNC_RESTORE_MP, 50)))
                    .isEqualTo(paid);

            verify(castle).updateFunctions(lord, Castle.FUNC_RESTORE_MP, 50, 65_000, week, !rented);
        }

        @Test
        void rent_shouldEndTheFunctionForNothing_atLevelZero() {
            when(castle.updateFunctions(lord, Castle.FUNC_SUPPORT, 0, 0, 0, false))
                    .thenReturn(true);

            assertThat(inPass(() -> payments.rent(lord, castle, Castle.FUNC_SUPPORT, 0)))
                    .isTrue();

            verify(castle).updateFunctions(lord, Castle.FUNC_SUPPORT, 0, 0, 0, false);
        }
    }

    @Nested
    class BuyCertificates {
        private final ChangedSetting<SevenSignsSettings> contest = ChangedSetting.of(GameSettings.SEVEN_SIGNS);

        @BeforeEach
        void fourBundlesAreSold() {
            when(castle.getTicketBuyCount()).thenReturn(4);
            doAnswer(step("bundle counted", null)).when(castle).setTicketBuyCount(anyInt());
        }

        @AfterEach
        void restore() {
            contest.close();
        }

        private boolean buy() {
            return inPass(() -> payments.buyCertificates(lord, castle));
        }

        @Test
        void buyCertificates_shouldTakeThePriceAndGiveABundle_inOneMove() {
            purse(10_000);
            final ClientPort port = lord.getPort();
            doAnswer(step("bundle given", null)).when(port).emit(any(MessageShown.class));

            assertThat(buy()).isTrue();

            assertThat(count(Inventory.ADENA_ID)).isZero();
            assertThat(count(CERTIFICATE)).isEqualTo(10);
            verify(castle).setTicketBuyCount(5);
            assertThat(steps)
                    .containsExactly("player paid in a move", "bundle given in a move", "bundle counted in a move");
        }

        @Test
        void buyCertificates_shouldDoNothing_whenOneAdenaIsMissing() {
            purse(9_999);

            assertThat(buy()).isFalse();

            assertThat(count(CERTIFICATE)).isZero();
            assertThat(steps).isEmpty();
        }

        @Test
        void buyCertificates_shouldGiveABundle_whenItCostsNothing() {
            contest.to("certificate.price=0");

            assertThat(buy()).isTrue();

            assertThat(count(CERTIFICATE)).isEqualTo(10);
            verify(castle).setTicketBuyCount(5);
        }

        @Test
        void buyCertificates_shouldGiveNothing_whenTheAdenaWasNotTaken() {
            nothingCanBeTaken();

            assertThat(buy()).isTrue();

            assertThat(count(CERTIFICATE)).isZero();
            verify(castle, never()).setTicketBuyCount(anyInt());
        }
    }
}
