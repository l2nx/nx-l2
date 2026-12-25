/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.WorkshopWindows;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreOpener;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OpenWorkshopHandler implements ContextCommandHandler<Player, OpenWorkshop> {
    private final StoreOpener opener;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, OpenWorkshop command) {
        if (!isComplete(command)) {
            PrivateStores.close(player);
            player.broadcastUserInfo();
            return;
        }
        if (player.isInsideZone(ZoneId.NO_STORE)) {
            player.tell(MessageKey.YOU_CANNOT_OPEN_A_PRIVATE_WORKSHOP_HERE);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!opener.mayOpen(player) || !mayOffer(player, command)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        Workshops.setOffers(player, command.offers());
        PrivateStores.open(player, PrivateStoreType.MANUFACTURE);
        Postures.sitDown(player);
        player.broadcastUserInfo();
        Replication.emit(player, WorkshopWindows.signOf(player));
    }

    /** A client closes its workshop by an empty list. */
    private static boolean isComplete(OpenWorkshop command) {
        return !command.offers().isEmpty()
                && command.offers().stream()
                        .allMatch(offer -> RecipeData.getInstance().getRecipeList(offer.recipeId()) != null);
    }

    // An honest player may have forgotten the recipe while the window was open, or have lost the skill for it with
    // its level or its class.
    private static boolean mayOffer(Player player, OpenWorkshop command) {
        for (WorkshopOffer offer : command.offers()) {
            if (offer.price() > GameSettings.ITEM.get().maxAdena()) {
                log.info("{} asks {} adena for the recipe {}", player, offer.price(), offer.recipeId());
                player.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
                return false;
            }
            if (!RecipeBooks.holds(player, offer.recipeId())
                    || !RecipeBooks.hasSkillFor(player, RecipeData.getInstance().getRecipeList(offer.recipeId()))) {
                player.tell(ServerText.WORKSHOP_ONLY_WHAT_YOU_CAN_CRAFT);
                return false;
            }
        }
        return true;
    }
}
