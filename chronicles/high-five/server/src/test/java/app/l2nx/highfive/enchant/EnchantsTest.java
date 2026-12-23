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
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantEnded.End;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enchant.EnchantResultType;
import app.l2nx.highfive.entity.item.enchant.EnchantScroll;
import app.l2nx.highfive.entity.item.enchant.EnchantSupportItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** Every end of an enchant, with real items: what is left of the item, the scroll and the support item. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class EnchantsTest {
    private static final int SWORD = 57_001;
    private static final int SCROLL = 57_002;
    private static final int SUPPORT = 57_003;
    /** Of a sword of grade D. */
    private static final int CRYSTAL = 1_458;

    private final EnchantScroll scrollData = mock(EnchantScroll.class);
    private final EnchantSupportItem supportData = mock(EnchantSupportItem.class);
    private int[] blacklist;
    private HeldItems items;
    private MockedStatic<EnchantItemData> data;
    private Player player;
    private Item sword;
    private Item scrolls;

    /** A sword +3 and ten scrolls, the window filled long enough ago. */
    @BeforeEach
    void fillTheWindow() {
        blacklist = PlayerConfig.ENCHANT_BLACKLIST;
        PlayerConfig.ENCHANT_BLACKLIST = new int[0];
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
        PlayerConfig.ENCHANT_BLACKLIST = blacklist;
    }

    private void ends(EnchantResultType result) {
        when(scrollData.calculateSuccess(any(), any(), any())).thenReturn(result);
        WorldLoopExtension.runInPass(() -> enchant(sword));
    }

    private void enchant(Item item) {
        Enchants.enchant(player, item.getObjectId(), true);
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
    void enchant_shouldTakeNothing_forAnItemThatCannotBeEnchanted() {
        PlayerConfig.ENCHANT_BLACKLIST = new int[] {SWORD};

        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(10);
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
    void cancel_shouldCloseTheWindow_andTakeNothing() {
        WorldLoopExtension.runInPass(() -> Enchants.cancel(player));

        assertThat(isWindowOpen()).isFalse();
        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).isEqualTo(new ScrollEnchantCancelled());
    }
}
