/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Players whose client is loading while others are sent away from a place: they are in no view, and a zone learns of them only
 * when they arrive. They are asked then, once, whether they have come to where nobody may be any more.
 */
public final class LateLeavers {
    private static final ComponentKey<Orders> ORDERS = ComponentKey.of(Orders.class);

    private LateLeavers() {}

    private static final class Orders {
        // By what they are sent away for: a second call for the same replaces the first.
        private final Map<Object, Order> byOccasion = new LinkedHashMap<>(2);
    }

    private record Order(Predicate<Player> stillDue, Consumer<Player> piece) {}

    static void expect(Object occasion, Predicate<Player> stillDue, Consumer<Player> piece) {
        for (Player player : World.getLoadingPlayers()) {
            Orders orders = ORDERS.get(player);
            if (orders == null) {
                orders = new Orders();
                ORDERS.attach(player, orders);
            }
            orders.byOccasion.put(occasion, new Order(stillDue, piece));
        }
    }

    /** The zones know the player again. */
    public static void arrived(Player player) {
        WorldPartition.assertOwner();
        final Orders orders = ORDERS.get(player);
        if (orders == null) {
            return;
        }
        ORDERS.detach(player);
        for (Order order : orders.byOccasion.values()) {
            if (order.stillDue.test(player)) {
                MassWork.run(Kind.CROWD, player, () -> {
                    if (player.isOnline() && !player.isTeleporting() && order.stillDue.test(player)) {
                        order.piece.accept(player);
                    }
                });
            }
        }
    }
}
