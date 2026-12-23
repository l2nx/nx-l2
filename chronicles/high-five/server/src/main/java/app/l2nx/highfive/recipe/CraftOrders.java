/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.recipe.model.CraftOrder;
import app.l2nx.highfive.world.movement.TeleportStarted;
import java.util.concurrent.TimeUnit;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * The 557 client asks for several pieces by a packet for each, all at once. They are made one after another, and each is
 * checked as if it were the first: what refuses one ends the order, and nothing is paid ahead.
 */
@Component
public class CraftOrders implements PlayerLifecycle {
    static final int MOST = 100;
    static final int INTERVAL_MILLIS = 100;

    /** One more piece: the first is made at once, so one less than {@link #MOST} may wait. */
    public static void add(Player player, CraftOrder wanted) {
        final CraftOrder running = CraftOrder.KEY.get(player);
        if (running == null) {
            CraftOrder.KEY.attach(player, wanted);
            MassWork.run(Kind.CRAFT, () -> next(player, wanted));
        } else if (!running.isSameAs(wanted)) {
            player.tell(ServerText.CRAFT_BUSY);
        } else if (running.getLeft() < (MOST - 1)) {
            running.setLeft(running.getLeft() + 1);
        } else if (!running.isToldFull()) {
            running.setToldFull(true);
            player.tell(ServerTextShown.builder(ServerText.CRAFT_ORDER_FULL)
                    .number(MOST)
                    .build());
        }
    }

    private static void next(Player player, CraftOrder order) {
        // Cancelled, and perhaps followed by another one.
        if (CraftOrder.KEY.get(player) != order) {
            return;
        }
        if ((order.getLeft() == 0) || !craft(player, order)) {
            CraftOrder.KEY.detach(player);
            return;
        }
        order.setLeft(order.getLeft() - 1);
        // Each walks through the whole bag for every material, and hundreds may craft at once.
        WorldPartition.loop()
                .schedule(
                        () -> MassWork.run(Kind.CRAFT, () -> next(player, order)),
                        INTERVAL_MILLIS,
                        TimeUnit.MILLISECONDS);
    }

    private static boolean craft(Player player, CraftOrder order) {
        if (order.getMasterHandle() == CraftOrder.NO_MASTER) {
            return Crafts.craft(player, order.getOffer().recipeId());
        }
        final Player master = World.getPlayer(order.getMasterHandle());
        if (master == null) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return Crafts.craftFor(player, master, order.getOffer());
    }

    @Override
    public void leaving(Player player) {
        CraftOrder.KEY.detach(player);
    }

    @EventListener
    void on(TeleportStarted teleport) {
        if (teleport.creature() instanceof Player player) {
            CraftOrder.KEY.detach(player);
        }
    }
}
