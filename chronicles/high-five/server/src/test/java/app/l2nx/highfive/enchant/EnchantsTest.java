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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.item.enchant.EnchantResultType;
import app.l2nx.highfive.entity.item.enchant.EnchantScroll;
import app.l2nx.highfive.entity.item.enchant.EnchantSupportItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestEnchantItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestExCancelEnchantItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestExTryToPutEnchantSupportItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestExTryToPutEnchantTargetItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.EnchantResult;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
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
import org.springframework.test.util.ReflectionTestUtils;

/** Every end of an enchant, with real items: what is left of the item, the scroll and the support item. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock("GeneralConfig")
class EnchantsTest {
    private static final int SWORD = 57_001;
    private static final int SCROLL = 57_002;
    private static final int SUPPORT = 57_003;
    /** Of a sword of grade D. */
    private static final int CRYSTAL = 1_458;

    private final GameClient client = mock(GameClient.class);
    private final EnchantScroll scrollData = mock(EnchantScroll.class);
    private final EnchantSupportItem supportData = mock(EnchantSupportItem.class);
    private int[] blacklist;
    private IllegalActionPunishmentType punishment;
    private HeldItems items;
    private MockedStatic<EnchantItemData> data;
    private Player player;
    private Item sword;
    private Item scrolls;

    /** A sword +3 and ten scrolls, the window filled long enough ago. */
    @BeforeEach
    void fillTheWindow() {
        blacklist = PlayerConfig.ENCHANT_BLACKLIST;
        punishment = GeneralConfig.DEFAULT_PUNISH;
        PlayerConfig.ENCHANT_BLACKLIST = new int[0];
        GeneralConfig.DEFAULT_PUNISH = IllegalActionPunishmentType.NONE;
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
            when(player.isOnline()).thenReturn(true);
            when(client.getPlayer()).thenReturn(player);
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
        GeneralConfig.DEFAULT_PUNISH = punishment;
    }

    private void ends(EnchantResultType result) {
        when(scrollData.calculateSuccess(any(), any(), any())).thenReturn(result);
        WorldLoopExtension.runInPass(() -> enchant(sword));
    }

    private void enchant(Item item) {
        run(new RequestEnchantItem(), item);
    }

    private void run(ClientPacket packet, Item... named) {
        final ByteBuf frame = Unpooled.buffer();
        for (Item item : named) {
            frame.writeIntLE(item.getObjectId());
        }
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }

    private long held(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private int level() {
        return WorldLoopExtension.callInPass(sword::getEnchantLevel);
    }

    /** What the client was told last: the number of the end, the crystals and how many. */
    private List<Object> told() {
        final ArgumentCaptor<EnchantResult> packets = ArgumentCaptor.forClass(EnchantResult.class);
        verify(player, atLeast(1)).sendPacket(packets.capture());
        final EnchantResult last = packets.getValue();
        return List.of(
                ReflectionTestUtils.getField(last, "result"),
                ReflectionTestUtils.getField(last, "crystal"),
                ReflectionTestUtils.getField(last, "count"));
    }

    private boolean isWindowOpen() {
        return WorldLoopExtension.callInPass(() -> EnchantWindows.isScrollOpen(player));
    }

    @Test
    void enchant_shouldRaiseTheLevelByOne_forOneScroll() {
        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(4);
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).containsExactly(0, 0, 0);
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void enchant_shouldBreakTheItemIntoCrystals_whenItFails() {
        ends(EnchantResultType.FAILURE);

        assertThat(held(SWORD)).isZero();
        assertThat(held(SCROLL)).isEqualTo(9);
        final long crystals = held(CRYSTAL);
        assertThat(crystals).isPositive();
        assertThat(told()).containsExactly(1, CRYSTAL, (int) crystals);
    }

    @Test
    void enchant_shouldSetTheLevelToZero_whenABlessedScrollFails() {
        when(scrollData.isBlessed()).thenReturn(true);

        ends(EnchantResultType.FAILURE);

        assertThat(held(SWORD)).isOne();
        assertThat(level()).isZero();
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).containsExactly(3, 0, 0);
    }

    @Test
    void enchant_shouldLeaveTheItemAsItIs_whenASafeScrollFails() {
        when(scrollData.isSafe()).thenReturn(true);

        ends(EnchantResultType.FAILURE);

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(9);
        assertThat(told()).containsExactly(5, 0, 0);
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
        assertThat(told()).containsExactly(2, 0, 0);
        assertThat(isWindowOpen()).isFalse();
    }

    @Test
    void enchant_shouldTakeNothing_whenTheItemWasPutInTheWindowAMomentAgo() {
        WorldLoopExtension.runInPass(() -> EnchantWindows.placeTarget(player, ClockBridge.gameMillis() - 1_999));

        ends(EnchantResultType.SUCCESS);

        assertThat(level()).isEqualTo(3);
        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).containsExactly(2, 0, 0);
    }

    @ParameterizedTest(name = "fits: {0}")
    @ValueSource(booleans = {true, false})
    void putItem_shouldTakeOnlyWhatTheScrollIsFor(boolean fits) {
        when(scrollData.isValid(any(), any())).thenReturn(fits);

        final boolean enchanting = WorldLoopExtension.callInPass(() -> {
            EnchantWindows.openWithScroll(player, scrolls);
            run(new RequestExTryToPutEnchantTargetItem(), sword);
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
            run(new RequestExTryToPutEnchantSupportItem(), support, sword);
            return EnchantWindows.supportOf(player);
        });

        assertThat(placed).isSameAs(fits ? support : null);
        assertThat(isWindowOpen()).isTrue();
    }

    @Test
    void cancel_shouldCloseTheWindow_andTakeNothing() {
        WorldLoopExtension.runInPass(() -> run(new RequestExCancelEnchantItem()));

        assertThat(isWindowOpen()).isFalse();
        assertThat(held(SCROLL)).isEqualTo(10);
        assertThat(told()).containsExactly(2, 0, 0);
    }
}
