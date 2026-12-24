/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantEnded.End;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantScrollPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportTakenOut;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enchant.EnchantResultType;
import app.l2nx.highfive.entity.item.enchant.EnchantScroll;
import app.l2nx.highfive.entity.item.enchant.EnchantSupportItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import java.time.Duration;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** Every end of an enchant, with real items: what is left of the item, the scroll and the support item. */
@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EnchantsTest {
    private static final int SWORD = 57_001;
    private static final int SCROLL = 57_002;
    private static final int SUPPORT = 57_003;
    private static final int BLADE = 57_004;
    /** Of a sword of grade D. */
    private static final int CRYSTAL = 1_458;

    private final EnchantScroll scrollData = mock(EnchantScroll.class);
    private final EnchantSupportItem supportData = mock(EnchantSupportItem.class);
    private HeldItems items;
    private MockedStatic<EnchantItemData> data;
    private Player player;
    private Item sword;
    private Item scrolls;
    private boolean windowStays;

    /** A sword +3 and ten scrolls, the window filled long enough ago. */
    @BeforeEach
    void fillTheWindow() {
        items = new HeldItems();
        final EnchantItemData enchants = mock(EnchantItemData.class);
        when(enchants.getEnchantScroll(any())).thenReturn(scrollData);
        when(enchants.getSupportItem(any())).thenReturn(supportData);
        data = mockStatic(EnchantItemData.class);
        data.when(EnchantItemData::getInstance).thenReturn(enchants);
        when(scrollData.isValid(any(), any())).thenReturn(true);
        when(scrollData.getChance(any(), any())).thenReturn(66d);

        items.template(CRYSTAL, "is_stackable", true);
        WorldLoopExtension.runInPass(() -> {
            player = items.player(80, 100, 1_000_000);
            sword = items.hold(
                    player.getInventory(),
                    items.weapon(
                            SWORD,
                            "crystal_type",
                            "D",
                            "crystal_count",
                            100,
                            "is_destroyable",
                            true,
                            "enchant_enabled",
                            true),
                    1);
            sword.setEnchantLevel(3);
            scrolls = items.hold(player.getInventory(), items.template(SCROLL, "is_stackable", true), 10);
            EnchantWindows.openWithScroll(player, scrolls);
            EnchantWindows.placeTarget(player, ClockBridge.gameMillis() - 2_000);
        });
    }

    @AfterEach
    void release() {
        data.close();
        items.close();
    }

    private void ends(EnchantResultType result) {
        when(scrollData.calculateSuccess(any(), any(), any())).thenReturn(result);
        WorldLoopExtension.runInPass(() -> Enchants.enchant(player, sword.getObjectId(), true, windowStays));
    }

    private long held(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private int level() {
        return WorldLoopExtension.callInPass(sword::getEnchantLevel);
    }

    private ViewEvent told() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(player, atLeast(1)).tell(events.capture());
        return events.getAllValues().stream()
                .filter(event -> (event instanceof EnchantEnded) || (event instanceof ScrollEnchantCancelled))
                .reduce((_, last) -> last)
                .orElseThrow();
    }

    private static EnchantEnded ended(End end, int level) {
        return EnchantEnded.builder().end(end).level(level).build();
    }

    private boolean isWindowOpen() {
        return WorldLoopExtension.callInPass(() -> EnchantWindows.isScrollOpen(player));
    }

    @Test
    void enchant_shouldRaiseTheLevelByOne_forOneScroll() {
        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(4);
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).isEqualTo(ended(End.SUCCEEDED, 4));
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void enchant_shouldBreakTheItemIntoCrystals_whenItFails() {
        ends(EnchantResultType.FAILURE);

        assertThat(held(SWORD)).isZero();
        assertThat(held(SCROLL)).isEqualTo(9);
        final long crystals = held(CRYSTAL);
        assertThat(crystals).isPositive();
        assertThat(told()).isEqualTo(new EnchantEnded(End.DESTROYED, CRYSTAL, (int) crystals, 0));
    }

    @Test
    void enchant_shouldSetTheLevelToZero_whenABlessedScrollFails() {
        when(scrollData.isBlessed()).thenReturn(true);

        ends(EnchantResultType.FAILURE);

        assertThat(held(SWORD)).isOne();
        assertThat(level()).isZero();
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).isEqualTo(ended(End.RESET, 0));
    }

    @Test
    void enchant_shouldLeaveTheItemAsItIs_whenASafeScrollFails() {
        when(scrollData.isSafe()).thenReturn(true);

        ends(EnchantResultType.FAILURE);

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).isEqualTo(ended(End.RETAINED, 3));
    }

    @ParameterizedTest
    @EnumSource(
            value = EnchantResultType.class,
            names = {"SUCCESS", "FAILURE"})
    void enchant_shouldUseUpTheSupportItem_howeverItEnds(EnchantResultType result) {
        WorldLoopExtension.runInPass(() -> EnchantWindows.placeSupport(
                player, items.hold(player.getInventory(), items.template(SUPPORT, "is_stackable", true), 5)));

        ends(result);

        assertThat(held(SUPPORT)).isEqualTo(4);
        assertThat(held(SCROLL)).isEqualTo(9);
    }

    @Test
    void enchant_shouldTakeNothing_whenTheScrollDoesNotFit() {
        when(scrollData.isValid(any(), any())).thenReturn(false);

        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void enchant_shouldTakeNothing_whenTheTablesHaveNoChanceForTheItem() {
        ends(EnchantResultType.ERROR);

        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void enchant_shouldTakeNothing_whenTheItemWasPutInTheWindowAMomentAgo() {
        WorldLoopExtension.runInPass(() -> EnchantWindows.placeTarget(player, ClockBridge.gameMillis() - 1_999));

        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
    }

    @ParameterizedTest(name = "fits: {0}")
    @ValueSource(booleans = {true, false})
    void putItem_shouldTakeOnlyWhatTheScrollIsFor(boolean fits) {
        when(scrollData.isValid(any(), any())).thenReturn(fits);

        final boolean enchanting = WorldLoopExtension.callInPass(() -> {
            EnchantWindows.openWithScroll(player, scrolls);
            Enchants.putItem(player, sword.getObjectId());
            return EnchantWindows.isEnchanting(player);
        });

        assertThat(enchanting).isEqualTo(fits);
        assertThat(isWindowOpen()).isEqualTo(fits);
    }

    @ParameterizedTest(name = "fits: {0}")
    @ValueSource(booleans = {true, false})
    void putSupport_shouldTakeOnlyWhatGoesWithTheScroll(boolean fits) {
        final Item support = WorldLoopExtension.callInPass(
                () -> items.hold(player.getInventory(), items.template(SUPPORT, "is_stackable", true), 5));
        when(scrollData.isValid(any(), any())).thenReturn(fits);

        final Item placed = WorldLoopExtension.callInPass(() -> {
            Enchants.putSupport(player, support.getObjectId(), sword.getObjectId());
            return EnchantWindows.supportOf(player);
        });

        assertThat(placed).isSameAs(fits ? support : null);
        assertThat(isWindowOpen()).isTrue();
    }

    @Test
    void enchant_shouldLeaveOnlyTheScrollsInAWindowThatStays() {
        WorldLoopExtension.runInPass(() -> EnchantWindows.placeSupport(
                player, items.hold(player.getInventory(), items.template(SUPPORT, "is_stackable", true), 5)));

        endsInAWindowThatStays();

        WorldLoopExtension.runInPass(() -> {
            assertThat(EnchantWindows.scrollOf(player)).isSameAs(scrolls);
            assertThat(EnchantWindows.supportOf(player)).isNull();
            assertThat(EnchantWindows.isEnchanting(player)).isFalse();
        });
    }

    @Test
    void enchant_shouldGoOnInAWindowThatStays() {
        endsInAWindowThatStays();
        rest(500);

        endsInAWindowThatStays();

        assertThat(level()).isEqualTo(5);
        assertThat(held(SCROLL)).isEqualTo(8);
    }

    @Test
    void enchant_shouldTakeNothing_whenItComesTooSoonAfterTheLastOne() {
        endsInAWindowThatStays();
        rest(499);

        endsInAWindowThatStays();

        verifyRefusedAfterTheFirst();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hindrances")
    void enchant_shouldTakeNothing_whenThePlayerCouldNotUseAScrollByNow(String name, Predicate<Player> hindrance) {
        endsInAWindowThatStays();
        rest(500);
        when(hindrance.test(player)).thenReturn(true);

        endsInAWindowThatStays();

        verifyRefusedAfterTheFirst();
    }

    static Stream<Arguments> hindrances() {
        return Stream.of(
                hindrance("dead", Player::isAlikeDead),
                hindrance("stunned", Player::isStunned),
                hindrance("paralyzed", Player::isParalyzed),
                hindrance("asleep", Player::isSleeping),
                hindrance("without control", Player::isControlBlocked),
                hindrance("riding", Player::isMounted),
                hindrance("casting", Player::isCastingNow),
                hindrance("in jail", player -> player.isInsideZone(ZoneId.JAIL)));
    }

    private static Arguments hindrance(String name, Predicate<Player> hindrance) {
        return Arguments.of(name, hindrance);
    }

    /** The window that was open, or a closed one: a scroll put in makes the next enchant no faster. */
    @ParameterizedTest(name = "closed before: {0}")
    @ValueSource(booleans = {true, false})
    void enchant_shouldTakeNothing_whenAScrollIsPutInToSkipTheRest(boolean closedBefore) {
        endsInAWindowThatStays();
        WorldLoopExtension.runInPass(() -> {
            if (closedBefore) {
                Enchants.cancel(player);
            }
            Enchants.putScroll(player, scrolls.getObjectId());
        });

        endsInAWindowThatStays();

        verifyRefusedAfterTheFirst();
    }

    @Test
    void enchant_shouldTakeNothing_whenTheScrollItselfMayNotBeUsedNow() {
        endsInAWindowThatStays();
        rest(500);
        WorldLoopExtension.runInPass(() -> scrolls.getTemplate().attach(mock(Condition.class)));

        endsInAWindowThatStays();

        verifyRefusedAfterTheFirst();
    }

    @Test
    void enchant_shouldTakeNothing_whenTheNextItemDoesNotFitTheScroll() {
        endsInAWindowThatStays();
        rest(500);
        when(scrollData.isValid(any(), any())).thenReturn(false);

        endsInAWindowThatStays();

        verifyRefusedAfterTheFirst();
    }

    @Test
    void enchant_shouldTakeNothing_whenTheScrollsHaveLeftTheBag() {
        endsInAWindowThatStays();
        rest(500);
        WorldLoopExtension.runInPass(
                () -> ItemTransfers.take(ItemProcessType.DESTROY, player, scrolls, scrolls.getCount(), null));

        endsInAWindowThatStays();

        assertThat(level()).isEqualTo(4);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
    }

    @Test
    void enchant_shouldCloseEvenAWindowThatStays_whenTheItemBreaks() {
        windowStays = true;

        ends(EnchantResultType.FAILURE);

        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void putItem_shouldBeRefused_whenTheWindowHasClosed() {
        WorldLoopExtension.runInPass(() -> {
            EnchantWindows.closeScroll(player);
            Enchants.putItem(player, sword.getObjectId());
        });

        verify(player).tell(new EnchantItemPlaced(0));
    }

    /** A client that does not say it has closed its window must not keep the player in the game. */
    @Test
    void windows_shouldNotHoldAPlayerWhoLeaves() {
        when(player.canLogout()).thenCallRealMethod();

        try (MockedStatic<AttackStanceTaskManager> stances = mockStatic(AttackStanceTaskManager.class)) {
            stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
            final boolean mayLeave = WorldLoopExtension.callInPass(() -> {
                EnchantWindows.openWithStone(player, scrolls);
                return player.canLogout();
            });

            assertThat(mayLeave).isTrue();
        }
        assertThat(held(SCROLL)).isEqualTo(10);
    }

    private void endsInAWindowThatStays() {
        windowStays = true;
        when(scrollData.calculateSuccess(any(), any(), any())).thenReturn(EnchantResultType.SUCCESS);
        WorldLoopExtension.runInPass(() -> Enchants.enchant(player, sword.getObjectId(), false, true));
    }

    private static void rest(int millis) {
        WorldLoopExtension.passAfter(Duration.ofMillis(millis));
    }

    private void verifyRefusedAfterTheFirst() {
        assertThat(level()).isEqualTo(4);
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void enchant_shouldCloseEvenAWindowThatStays_whenTheLastScrollIsUsedUp() {
        windowStays = true;
        WorldLoopExtension.runInPass(() -> scrolls.setCount(1));

        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(4);
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void putScroll_shouldOpenTheWindowWithIt() {
        WorldLoopExtension.runInPass(() -> {
            EnchantWindows.closeScroll(player);
            Enchants.putScroll(player, scrolls.getObjectId());

            assertThat(EnchantWindows.scrollOf(player)).isSameAs(scrolls);
        });
        final int scroll = WorldLoopExtension.callInPass(scrolls::getObjectId);
        verify(player).tell(new EnchantScrollPlaced(scroll));
    }

    @Test
    void putScroll_shouldCloseTheWindow_whenTheItemIsNoScroll() {
        when(EnchantItemData.getInstance().getEnchantScroll(any())).thenReturn(null);

        WorldLoopExtension.runInPass(() -> Enchants.putScroll(player, sword.getObjectId()));

        verify(player).tell(new EnchantScrollPlaced(0));
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void takeSupportOut_shouldLeaveTheScrollInTheWindow() {
        WorldLoopExtension.runInPass(() -> {
            EnchantWindows.placeSupport(
                    player, items.hold(player.getInventory(), items.template(SUPPORT, "is_stackable", true), 5));
            Enchants.takeSupportOut(player);

            assertThat(EnchantWindows.supportOf(player)).isNull();
            assertThat(EnchantWindows.scrollOf(player)).isSameAs(scrolls);
        });
        verify(player).tell(new EnchantSupportTakenOut());
    }

    @Test
    void cancel_shouldCloseTheWindow_andTakeNothing() {
        WorldLoopExtension.runInPass(() -> Enchants.cancel(player));

        assertThat(isWindowOpen()).isFalse();
        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
    }

    /** What is on offer may not be broken or changed under the eyes of the other player. */
    @ParameterizedTest(name = "in an exchange: {0}, else with an open store")
    @ValueSource(booleans = {true, false})
    void window_shouldClose_whileThePlayerDealsWithSomebody(boolean inAnExchange) {
        when(scrollData.calculateSuccess(any(), any(), any())).thenReturn(EnchantResultType.SUCCESS);
        try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
                MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class)) {
            exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(inAnExchange);
            stores.when(() -> PrivateStores.isOpen(player)).thenReturn(!inAnExchange);

            WorldLoopExtension.runInPass(() -> {
                Enchants.enchant(player, sword.getObjectId(), true, true);
                assertThat(EnchantWindows.isScrollOpen(player))
                        .as("after an enchant")
                        .isFalse();
                Enchants.putScroll(player, scrolls.getObjectId());
                assertThat(EnchantWindows.isScrollOpen(player))
                        .as("after a scroll")
                        .isFalse();
            });
        }

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(10);
    }

    @ParameterizedTest(name = "with a blessed scroll: {0}")
    @ValueSource(booleans = {true, false})
    void enchant_shouldTakeAWornItemOff_whenItFails(boolean blessed) {
        when(scrollData.isBlessed()).thenReturn(blessed);
        when(scrollData.calculateSuccess(any(), any(), any())).thenReturn(EnchantResultType.FAILURE);
        final Item worn = WorldLoopExtension.callInPass(() -> {
            final Item blade = items.hold(
                    player.getInventory(),
                    items.weapon(BLADE, "bodypart", "rhand", "is_destroyable", true, "enchant_enabled", true),
                    1);
            player.getInventory().equipItem(blade);
            assertThat(blade.isEquipped()).isTrue();

            Enchants.enchant(player, blade.getObjectId(), true, false);
            return blade;
        });

        assertThat(WorldLoopExtension.callInPass(worn::isEquipped)).isFalse();
        assertThat(held(BLADE)).isEqualTo(blessed ? 1 : 0);
        // It has no crystals, so nothing is left of it.
        assertThat(told()).isEqualTo(ended(blessed ? End.RESET : End.DESTROYED, 0));
    }

    @Test
    void putItem_shouldRefuseAnItemThatIsGone_withoutPunishment_andWaitForAnother() {
        final int gone = 1;

        try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
            final boolean enchanting = WorldLoopExtension.callInPass(() -> {
                EnchantWindows.openWithScroll(player, scrolls);
                Enchants.putItem(player, gone);
                assertThat(EnchantWindows.isEnchanting(player)).isFalse();

                Enchants.putItem(player, sword.getObjectId());
                return EnchantWindows.isEnchanting(player);
            });

            assertThat(enchanting).isTrue();
            punishments.verifyNoInteractions();
        }
        verify(player).tell(MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
        verify(player).tell(new EnchantItemPlaced(0));
    }

    @Test
    void window_shouldTakeOnlyWhatThePlayerHas() {
        final int ofSomebodyElse = 1;
        final int swordHandle = WorldLoopExtension.callInPass(sword::getObjectId);
        WorldLoopExtension.runInPass(() -> {
            Enchants.putSupport(player, ofSomebodyElse, swordHandle);
            assertThat(EnchantWindows.supportOf(player)).isNull();

            EnchantWindows.openWithScroll(player, scrolls);
            Enchants.putItem(player, ofSomebodyElse);
            assertThat(EnchantWindows.isEnchanting(player)).isFalse();

            Enchants.enchant(player, ofSomebodyElse, false, false);
        });

        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
        assertThat(isWindowOpen()).isFalse();
    }
}
