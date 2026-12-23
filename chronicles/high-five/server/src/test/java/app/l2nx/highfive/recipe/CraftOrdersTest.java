/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.model.CraftOrder;
import app.l2nx.highfive.world.movement.TeleportStarted;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CraftOrdersTest {
    private static final int RECIPE = 9;
    private static final int MASTER = 7;
    private static final WorkshopOffer SEEN = new WorkshopOffer(RECIPE, 500);

    private final Player player = mock(Player.class);
    private final Player master = mock(Player.class);
    private MockedStatic<Crafts> crafts;
    private MockedStatic<World> world;

    @BeforeEach
    void setUp() {
        crafts = mockStatic(Crafts.class);
        crafts.when(() -> Crafts.craft(player, RECIPE)).thenReturn(true);
        crafts.when(() -> Crafts.craftFor(player, master, SEEN)).thenReturn(true);
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(MASTER)).thenReturn(master);
    }

    @AfterEach
    void release() {
        WorldLoopExtension.runInPass(() -> CraftOrder.KEY.detach(player));
        crafts.close();
        world.close();
    }

    @Test
    void add_shouldMakeEveryPieceAskedFor_oneAfterAnother() {
        order(10);
        verifyPieces(1);

        rest(100);
        verifyPieces(2);
        rests(20);

        verifyPieces(10);
        assertThat(isRunning()).isFalse();
    }

    @Test
    void add_shouldEndTheOrder_whenAPieceIsRefused() {
        order(10);
        rests(4);
        crafts.when(() -> Crafts.craft(player, RECIPE)).thenReturn(false);
        rests(20);

        // Five made, the sixth refused, none tried after it.
        verifyPieces(6);
        assertThat(isRunning()).isFalse();
    }

    @Test
    void add_shouldTakeNoMoreThanAHundred_andSaySoOnce() {
        order(150);
        rests(120);

        verifyPieces(100);
        verify(player, times(1))
                .tell(ServerTextShown.builder(ServerText.CRAFT_ORDER_FULL)
                        .number(100)
                        .build());
    }

    @Test
    void add_shouldRefuseAnotherRecipe_whileTheOrderRuns() {
        order(2);
        WorldLoopExtension.runInPass(() -> CraftOrders.add(player, self(RECIPE + 1)));
        rests(5);

        verify(player).tell(ServerText.CRAFT_BUSY);
        crafts.verify(() -> Crafts.craft(player, RECIPE + 1), never());
        verifyPieces(2);
    }

    @Test
    void add_shouldAskTheMasterForEachPieceAtThePriceSeen() {
        WorldLoopExtension.runInPass(() -> {
            CraftOrders.add(player, new CraftOrder(MASTER, SEEN));
            CraftOrders.add(player, new CraftOrder(MASTER, SEEN));
            // For another price it is another order.
            CraftOrders.add(player, new CraftOrder(MASTER, new WorkshopOffer(RECIPE, 600)));
        });
        rests(5);

        crafts.verify(() -> Crafts.craftFor(player, master, SEEN), times(2));
        crafts.verify(() -> Crafts.craftFor(any(), any(), any()), times(2));
    }

    @Test
    void add_shouldEndTheOrder_whenTheMasterHasLeft() {
        WorldLoopExtension.runInPass(() -> {
            CraftOrders.add(player, new CraftOrder(MASTER, SEEN));
            CraftOrders.add(player, new CraftOrder(MASTER, SEEN));
        });
        world.when(() -> World.getPlayer(MASTER)).thenReturn(null);
        rests(5);

        crafts.verify(() -> Crafts.craftFor(any(), any(), any()), times(1));
        assertThat(isRunning()).isFalse();
    }

    @Test
    void order_shouldEnd_whenThePlayerTeleportsOrLeaves() {
        order(10);
        WorldLoopExtension.runInPass(() -> new CraftOrders().on(new TeleportStarted(player)));
        rests(5);
        verifyPieces(1);

        order(10);
        WorldLoopExtension.runInPass(() -> new CraftOrders().leaving(player));
        rests(5);
        verifyPieces(2);
    }

    /** The timer of the cancelled order is still under way when the next one begins. */
    @Test
    void order_shouldKeepItsPace_whenItFollowsACancelledOne() {
        order(10);
        WorldLoopExtension.runInPass(() -> new CraftOrders().on(new TeleportStarted(player)));
        order(10);
        verifyPieces(2);

        rest(100);

        verifyPieces(3);
    }

    private void order(int pieces) {
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < pieces; i++) {
                CraftOrders.add(player, self(RECIPE));
            }
        });
    }

    private static CraftOrder self(int recipe) {
        return new CraftOrder(CraftOrder.NO_MASTER, new WorkshopOffer(recipe, 0));
    }

    private static void rests(int times) {
        for (int i = 0; i < times; i++) {
            rest(100);
        }
    }

    private static void rest(int millis) {
        WorldLoopExtension.passAfter(Duration.ofMillis(millis));
    }

    private void verifyPieces(int tried) {
        crafts.verify(() -> Crafts.craft(any(), anyInt()), times(tried));
    }

    private boolean isRunning() {
        return WorldLoopExtension.callInPass(() -> CraftOrder.KEY.get(player) != null);
    }
}
