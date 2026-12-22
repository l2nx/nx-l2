/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.util.ArrayList;
import java.util.List;

/** A player sits down like in a private store and casts buffs on others at a price. */
public final class BuffSales {
    private static final ComponentKey<BuffSale> BUFF_SALE = ComponentKey.of(BuffSale.class);
    private static final BuffSale NOTHING = new BuffSale(false, List.of());

    private BuffSales() {}

    public static boolean isOpen(Player player) {
        return saleOf(player).open();
    }

    /** What the player has set, also while the sale is closed. */
    public static List<BuffOffer> offersOf(Player player) {
        return saleOf(player).offers();
    }

    /** @return {@code null} when the player does not offer the buff */
    public static BuffOffer offerOf(Player player, int skillId) {
        return offersOf(player).stream()
                .filter(offer -> offer.skillId() == skillId)
                .findFirst()
                .orElse(null);
    }

    /** Adds the buff, or changes its price. */
    public static void offer(Player player, int skillId, long price) {
        final List<BuffOffer> offers = new ArrayList<>(offersOf(player));
        final BuffOffer offer = new BuffOffer(skillId, price);
        final int at = offers.indexOf(offerOf(player, skillId));
        if (at < 0) {
            offers.add(offer);
        } else {
            offers.set(at, offer);
        }
        change(player, isOpen(player), offers);
    }

    public static void withdraw(Player player, int skillId) {
        change(
                player,
                isOpen(player),
                offersOf(player).stream()
                        .filter(offer -> offer.skillId() != skillId)
                        .toList());
    }

    public static void open(Player player) {
        change(player, true, offersOf(player));
    }

    /** The offers stay for the next time. */
    public static void close(Player player) {
        if (isOpen(player)) {
            change(player, false, offersOf(player));
        }
    }

    private static void change(Player player, boolean open, List<BuffOffer> offers) {
        BUFF_SALE.attach(player, new BuffSale(open, List.copyOf(offers)));
    }

    private static BuffSale saleOf(Player player) {
        final BuffSale sale = BUFF_SALE.get(player);
        return sale == null ? NOTHING : sale;
    }

    public record BuffOffer(int skillId, long price) {}

    /** Not there until the player offers the first buff. */
    private record BuffSale(boolean open, List<BuffOffer> offers) {}
}
