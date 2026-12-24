/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shop.view.TriedOnShown;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.logging.RecordedLogs;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TryOnItemsHandlerTest {
    private static final int MERCHANT = 268_439_061;
    private static final int MERCHANT_NPC_ID = 30_001;
    private static final int LIST_ID = 3_000_100;
    private static final int ITEM_ID = 68;

    private final Player player = WorldTestObjects.player(268_439_060);

    @ParameterizedTest(name = "in reach: {0}, a list of this merchant: {1}")
    @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
    void handle_shouldTryOn_onlyTheListOfTheMerchantInReach(boolean inReach, boolean ownList, boolean triesOn) {
        final ItemTemplate nowhereWorn = mock(ItemTemplate.class);
        when(nowhereWorn.getBodyPart()).thenReturn(BodyPart.NONE);

        final BuyListHolder list = tryOn(nowhereWorn, inReach, ownList);

        verify(list, times(triesOn ? 1 : 0)).getProductByItemId(anyInt());
    }

    @ParameterizedTest(name = "a {0} and a {1}: {2}")
    @CsvSource({"KAMAEL, RAPIER, true", "HUMAN, RAPIER, false", "KAMAEL, SWORD, true"})
    void handle_shouldShowWhatTheRaceMayWear(Race race, WeaponType type, boolean shown) {
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getBodyPart()).thenReturn(BodyPart.R_HAND);
        when(weapon.getItemType()).thenReturn(type);
        when(player.getRace()).thenReturn(race);

        try (MockedStatic<Items> items = mockStatic(Items.class)) {
            items.when(() -> Items.charge(any(), any(), anyInt(), anyLong(), any()))
                    .thenReturn(true);
            tryOn(weapon, true, true);
        }

        verify(player, times(shown ? 1 : 0)).tell(new TriedOnShown(Map.of(Inventory.PAPERDOLL_RHAND, ITEM_ID)));
    }

    @Test
    void handle_shouldTryNothingOn_whenTheListDoesNotHoldIt() {
        try (MockedStatic<Items> items = mockStatic(Items.class);
                RecordedLogs logs = RecordedLogs.of(RefusalLog.class)) {
            tryOn(null, true, true);

            items.verifyNoInteractions();
            assertThat(logs.events()).hasSize(1);
        }
    }

    /** @param worn {@code null} when the list does not hold the item asked for */
    private BuyListHolder tryOn(ItemTemplate worn, boolean inReach, boolean ownList) {
        final Npc merchant = mock(Npc.class);
        when(merchant.getObjectId()).thenReturn(MERCHANT);
        when(merchant.getId()).thenReturn(MERCHANT_NPC_ID);
        when(merchant.canInteract(player)).thenReturn(inReach);
        final BuyListHolder list = mock(BuyListHolder.class);
        when(list.isNpcAllowed(MERCHANT_NPC_ID)).thenReturn(ownList);
        final Product product = mock(Product.class);
        when(product.getItem()).thenReturn(worn);
        when(list.getProductByItemId(ITEM_ID)).thenReturn(worn == null ? null : product);
        final BuyListData lists = mock(BuyListData.class);
        when(lists.getBuyList(LIST_ID)).thenReturn(list);
        final AccessLevel accessLevel = mock(AccessLevel.class);
        when(accessLevel.allowTransaction()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(accessLevel);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(player.getClient()).thenReturn(client);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<BuyListData> data = mockStatic(BuyListData.class);
                    MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
                data.when(BuyListData::getInstance).thenReturn(lists);
                world.when(() -> World.findObject(MERCHANT)).thenReturn(merchant);
                NpcServices.open(player, NpcService.EQUIPMENT_PREVIEW, merchant);
                new TryOnItemsHandler().handle(player, new TryOnItems(LIST_ID, List.of(ITEM_ID)));
            }
        });

        return list;
    }
}
