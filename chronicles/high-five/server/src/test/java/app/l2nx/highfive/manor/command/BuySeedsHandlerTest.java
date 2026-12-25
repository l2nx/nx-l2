/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class BuySeedsHandlerTest {
    private static final int MANOR_ID = 3;
    private static final int SEED_ID = 5016;

    private HeldItems items;
    private Player player;
    private PlayerInventory inventory;
    private EtcItem adena;
    private final GameClient client = mock(GameClient.class);
    private final Castle castle = mock(Castle.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final SeedProduction stock = new SeedProduction(SEED_ID, 10, 50, 10);
    private final List<String> actual = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM);

    @BeforeEach
    void playerFacesTheManorManager() {
        items = new HeldItems();
        player = items.player(80, 80, 1000);
        inventory = player.getInventory();
        adena = items.adena();
        items.template(SEED_ID, "is_stackable", true, "weight", 1);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(player.getClient()).thenReturn(client);

        final Merchant manager = mock(Merchant.class);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getParameters()).thenReturn(new StatSet(Map.<String, Object>of("manor_id", MANOR_ID)));
        when(manager.getTemplate()).thenReturn(template);
        when(manager.canInteract(player)).thenReturn(true);
        final MockedStatic<Talks> talks = mockStatic(Talks.class);
        talks.when(() -> Talks.npcOf(player)).thenReturn(manager);
        bridges.add(talks);
        when(manor.getSeedProduct(MANOR_ID, SEED_ID, false)).thenReturn(stock);
        bind(CastleManorManager.class, CastleManorManager::getInstance, manor);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(MANOR_ID)).thenReturn(castle);
        bind(CastleManager.class, CastleManager::getInstance, castles);

        maxAdena.to("max-adena=1000000");
    }

    @AfterEach
    void tearDown() {
        bridges.forEach(MockedStatic::close);
        items.close();
        maxAdena.close();
    }

    @Nested
    class Buy {
        @Test
        void handle_shouldChargeThePriceFillTheTreasuryAndSaveTheStock_inOneMove() {
            doAnswer(_ -> actual.add("treasury filled, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .deposit(200L);
            doAnswer(_ -> actual.add("stock joined, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(manor)
                    .joinMove(MANOR_ID);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(4);
                assertHeld(800, 4, 6);
            });

            assertThat(actual).containsExactly("treasury filled, moving true", "stock joined, moving true");
        }

        @Test
        void handle_shouldChangeNothing_whenThePlayerIsTooPoor() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 199);
                buy(4);
                assertHeld(199, 0, 10);
            });
        }

        @Test
        void handle_shouldChangeNothing_whenTheLinesTogetherExceedTheStock() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(6, 6);
                assertHeld(1000, 0, 10);
            });
        }

        @Test
        void handle_shouldChangeNothing_whenTheLinesTogetherCostMoreThanAnybodyMayHold() {
            maxAdena.to("max-adena=400");

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 400);
                buy(5, 5);
                assertHeld(400, 0, 10);
            });
        }
    }

    private void assertHeld(long money, long seeds, long left) {
        assertThat(inventory.getAdena()).isEqualTo(money);
        assertThat(inventory.getInventoryItemCount(SEED_ID, -1)).isEqualTo(seeds);
        assertThat(stock.getAmount()).isEqualTo(left);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void buy(long... lines) {
        new BuySeedsHandler()
                .handle(
                        player,
                        new BuySeeds(
                                MANOR_ID,
                                LongStream.of(lines)
                                        .mapToObj(count -> new BuySeeds.Line(SEED_ID, count))
                                        .toList()));
    }
}
