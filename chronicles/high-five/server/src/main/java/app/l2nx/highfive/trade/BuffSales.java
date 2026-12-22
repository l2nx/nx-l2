/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Buffs that a player sells to others at a price. The seller sits in a {@code PACKAGE_SELL} store, which is opened before
 * the sale: {@link PrivateStores} ends the sale with every change of the store.
 */
public final class BuffSales {
    private static final ComponentKey<OpenSale> OPEN_SALE = ComponentKey.of(OpenSale.class);
    private static final ComponentKey<Offers> OFFERS = ComponentKey.of(Offers.class);

    private BuffSales() {}

    public static boolean isOpen(Player player) {
        return OPEN_SALE.get(player) != null;
    }

    public static void open(Player player) {
        OPEN_SALE.attach(player, new OpenSale());
    }

    /** The offers stay for the next time. */
    public static void close(Player player) {
        OPEN_SALE.detach(player);
    }

    /** What the player has set, also while the sale is closed. */
    public static List<BuffOffer> offersOf(Player player) {
        return List.copyOf(offersBySkill(player).values());
    }

    /** @return {@code null} when the player does not offer the buff */
    public static BuffOffer offerOf(Player player, int skillId) {
        return offersBySkill(player).get(skillId);
    }

    /** Adds the buff, or changes its price. */
    public static void setOffer(Player player, int skillId, long price) {
        final Map<Integer, BuffOffer> offers = new LinkedHashMap<>(offersBySkill(player));
        offers.put(skillId, new BuffOffer(skillId, price));
        OFFERS.attach(player, new Offers(offers));
    }

    public static void withdraw(Player player, int skillId) {
        final Map<Integer, BuffOffer> offers = new LinkedHashMap<>(offersBySkill(player));
        offers.remove(skillId);
        OFFERS.attach(player, new Offers(offers));
    }

    private static Map<Integer, BuffOffer> offersBySkill(Player player) {
        final Offers offers = OFFERS.get(player);
        return offers == null ? Map.of() : offers.bySkill();
    }

    public record BuffOffer(int skillId, long price) {}

    /** The player sells buffs now. */
    private record OpenSale() {}

    /** In the order the player has added them. */
    private record Offers(Map<Integer, BuffOffer> bySkill) {}
}
