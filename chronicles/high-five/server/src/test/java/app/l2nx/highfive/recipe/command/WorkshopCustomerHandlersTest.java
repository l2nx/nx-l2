/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.recipe.Crafts;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.WorkshopWindows;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** What a customer asks of a workshop. */
class WorkshopCustomerHandlersTest {
    private static final int MASTER = 7;
    private static final int RECIPE = 9;

    private final Player customer = mock(Player.class);
    private final Player master = mock(Player.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final MockedStatic<World> world = mockStatic(World.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<WorkshopWindows> windows = mockStatic(WorkshopWindows.class);
    private final MockedStatic<Crafts> crafts = mockStatic(Crafts.class);

    @BeforeEach
    void setUp() {
        final GameClient client = mock(GameClient.class);
        when(customer.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.CRAFT)).thenReturn(true);
        when(master.isTargetable()).thenReturn(true);
        when(master.isVisibleFor(customer)).thenReturn(true);
        world.when(() -> World.findObject(MASTER)).thenReturn(master);
        world.when(() -> World.getPlayer(MASTER)).thenReturn(master);
        stores.when(() -> PrivateStores.kindOf(master)).thenReturn(PrivateStoreType.MANUFACTURE);
    }

    @AfterEach
    void release() {
        world.close();
        stores.close();
        windows.close();
        crafts.close();
    }

    @Test
    void show_shouldTakeTheMasterTheClientNames() {
        new ShowWorkshopHandler().handle(customer, new ShowWorkshop(MASTER));

        windows.verify(() -> WorkshopWindows.show(customer, master));
    }

    @Test
    void show_shouldTakeTheSelectedPlayer_whenTheClientNamesNobody() {
        when(customer.getTarget()).thenReturn(master);

        new ShowWorkshopHandler().handle(customer, new ShowWorkshop(ShowWorkshop.THE_SELECTED));

        windows.verify(() -> WorkshopWindows.show(customer, master));
    }

    @ParameterizedTest(name = "{0}, {1} away")
    @CsvSource({"NONE, 0", "SELL, 0", "MANUFACTURE, 151"})
    void windows_shouldNotOpen_whenTheWorkshopIsClosedOrFarAway(PrivateStoreType kind, int distance) {
        stores.when(() -> PrivateStores.kindOf(master)).thenReturn(kind);
        when(master.getX()).thenReturn(distance);

        new ShowWorkshopHandler().handle(customer, new ShowWorkshop(MASTER));
        new ShowWorkshopCraftHandler().handle(customer, new ShowWorkshopCraft(MASTER, RECIPE));

        windows.verify(() -> WorkshopWindows.show(any(), any()), never());
        windows.verify(() -> WorkshopWindows.showCraft(any(), any(), anyInt()), never());
    }

    @Test
    void showCraft_shouldShowTheRecipe() {
        new ShowWorkshopCraftHandler().handle(customer, new ShowWorkshopCraft(MASTER, RECIPE));

        windows.verify(() -> WorkshopWindows.showCraft(customer, master, RECIPE));
    }

    @Test
    void order_shouldCraftForThePriceTheCustomerSaw() {
        new OrderCraftHandler().handle(customer, new OrderCraft(MASTER, new WorkshopOffer(RECIPE, 500), false));

        crafts.verify(() -> Crafts.craftFor(customer, master, new WorkshopOffer(RECIPE, 500)));
    }

    @Test
    void order_shouldBeDropped_whenItComesTooSoon() {
        when(limits.admits(PacketLimit.CRAFT)).thenReturn(false);

        new OrderCraftHandler().handle(customer, new OrderCraft(MASTER, new WorkshopOffer(RECIPE, 500), false));
        new CraftItemHandler().handle(customer, new CraftItem(RECIPE, false));

        crafts.verify(() -> Crafts.craftFor(any(), any(), any()), never());
        crafts.verify(() -> Crafts.craft(any(), anyInt()), never());
    }
}
