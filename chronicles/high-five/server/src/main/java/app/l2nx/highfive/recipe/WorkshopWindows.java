/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.recipe.view.WorkshopCraftShown;
import app.l2nx.highfive.recipe.view.WorkshopEditorShown;
import app.l2nx.highfive.recipe.view.WorkshopShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.view.StoreSignShown;
import java.util.List;

/** What the owner and the customers of a workshop see of it. */
public final class WorkshopWindows {
    private WorkshopWindows() {}

    /** The owner closes any store it has open and gets up to set the workshop up. */
    public static void edit(Player owner, boolean dwarven) {
        if (owner.isAlikeDead() || owner.isMounted() || BuffSales.isOpen(owner)) {
            owner.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (PrivateStores.isOpen(owner)) {
            PrivateStores.close(owner);
            owner.broadcastUserInfo();
        }
        if (Seats.isSitting(owner)) {
            Postures.standUp(owner);
        }
        final boolean showsDwarven = dwarven && (RecipeBooks.dwarvenCraftLevelOf(owner) > 0);
        Workshops.dropOffersNotShown(owner, dwarven);
        owner.tell(WorkshopEditorShown.builder()
                .ownerHandle(owner.getObjectId())
                .adena(owner.getAdena())
                .dwarven(dwarven)
                .recipeIds((showsDwarven ? RecipeBooks.dwarvenOf(owner) : RecipeBooks.commonOf(owner))
                        .stream().map(RecipeList::getId).toList())
                .offers(Workshops.offersOf(owner))
                .build());
    }

    public static void show(Player customer, Player master) {
        customer.tell(WorkshopShown.builder()
                .masterHandle(master.getObjectId())
                .mp((int) master.getCurrentMp())
                .maxMp(master.getMaxMp())
                .adena(customer.getAdena())
                .offers(Workshops.offersOf(master))
                .build());
    }

    /** Nothing but an end of the click when the master does not offer the recipe any more. */
    public static void showCraft(Player customer, Player master, int recipeId) {
        final WorkshopOffer offer = Workshops.offerOf(master, recipeId);
        customer.tell(offer == null ? ActionCancelled.INSTANCE : WorkshopCraftShown.of(master, offer));
    }

    /** Nothing without an open workshop. */
    public static void showSign(Player owner, List<Player> viewers) {
        if (PrivateStores.kindOf(owner) == PrivateStoreType.MANUFACTURE) {
            Replication.tell(owner, viewers, signOf(owner));
        }
    }

    public static StoreSignShown signOf(Player owner) {
        return new StoreSignShown(owner.getObjectId(), PrivateStoreType.MANUFACTURE, Workshops.titleOf(owner));
    }
}
