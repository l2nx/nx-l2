/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.recipe.model.Workshop;
import app.l2nx.highfive.recipe.repository.WorkshopTable;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.LocationUtil;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * The private workshops: a player sits down and crafts for others at a price. Whether the workshop is open is the
 * private store type of the player.
 */
@Component
@RequiredArgsConstructor
public class Workshops implements PlayerLifecycle {
    private static final int REACH = 150;

    private final WorkshopTable table;

    /** Whether the customer stands at it and may look and order. */
    public static boolean isOpenFor(Player customer, Player master) {
        return (PrivateStores.kindOf(master) == PrivateStoreType.MANUFACTURE)
                && ((master.getInstanceId() == customer.getInstanceId()) || (customer.getInstanceId() == -1))
                && LocationUtil.checkIfInRange(REACH, customer, master, true);
    }

    public static List<WorkshopOffer> offersOf(Player player) {
        return Workshop.KEY.require(player).offers();
    }

    /** @return {@code null} when the player does not offer the recipe */
    public static WorkshopOffer offerOf(Player player, int recipeId) {
        return offersOf(player).stream()
                .filter(offer -> offer.recipeId() == recipeId)
                .findFirst()
                .orElse(null);
    }

    /** @return {@code null} without a title */
    public static String titleOf(Player player) {
        return Workshop.KEY.require(player).title();
    }

    /** The client may name a recipe twice. It is offered once, where it was named first and for the price named last. */
    public static void setOffers(Player player, List<WorkshopOffer> offers) {
        final Map<Integer, WorkshopOffer> byRecipe = new LinkedHashMap<>();
        offers.forEach(offer -> byRecipe.put(offer.recipeId(), offer));
        Workshop.KEY.attach(player, new Workshop(titleOf(player), List.copyOf(byRecipe.values())));
    }

    /** @param title blank for none */
    public static void setTitle(Player player, String title) {
        Workshop.KEY.attach(player, new Workshop(StringUtils.stripToNull(title), offersOf(player)));
    }

    /**
     * The window in which a player sets the offers shows either the dwarven or the common recipes the player holds. What it
     * cannot show is taken off the list when it opens.
     */
    public static void dropOffersNotShown(Player player, boolean dwarven) {
        final Set<Integer> shown = (dwarven ? RecipeBooks.dwarvenOf(player) : RecipeBooks.commonOf(player))
                .stream().map(RecipeList::getId).collect(Collectors.toSet());
        setOffers(
                player,
                offersOf(player).stream()
                        .filter(offer -> shown.contains(offer.recipeId()))
                        .toList());
    }

    @Override
    public void loaded(Player player, SavedRows rows) {
        final List<WorkshopOffer> offers = rows.of(table).stream()
                .map(row -> new WorkshopOffer(row.id().recipeId(), row.price()))
                .toList();
        Workshop.KEY.attach(player, new Workshop(null, offers));
    }
}
