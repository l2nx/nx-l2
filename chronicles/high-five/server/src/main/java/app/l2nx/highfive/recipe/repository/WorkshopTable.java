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
package app.l2nx.highfive.recipe.repository;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.model.Workshop;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Reads and writes nothing on a server that does not keep the offers over a logout. */
@Component
@RequiredArgsConstructor
public class WorkshopTable implements PlayerTable<CharacterRecipeShopItem.Key, CharacterRecipeShopItem> {
    private final CharacterRecipeShopRepository offers;

    @Override
    public String name() {
        return "character_recipe_shop_items";
    }

    @Override
    public List<CharacterRecipeShopItem> read(Collection<UUID> characterIds) {
        return GameSettings.CRAFTING.get().offersKept() ? offers.findAllByCharacterIds(characterIds) : List.of();
    }

    @Override
    public UUID characterOf(CharacterRecipeShopItem row) {
        return row.id().characterId();
    }

    @Override
    public CharacterRecipeShopItem.Key key(CharacterRecipeShopItem row) {
        return row.id();
    }

    @Override
    public List<CharacterRecipeShopItem> rows(Player player) {
        final List<CharacterRecipeShopItem> rows = new ArrayList<>();
        if (GameSettings.CRAFTING.get().offersKept()) {
            for (WorkshopOffer offer : Workshop.KEY.require(player).offers()) {
                rows.add(CharacterRecipeShopItem.builder()
                        .id(new CharacterRecipeShopItem.Key(player.getCharacterId(), offer.recipeId()))
                        .price(offer.price())
                        .sortOrder(rows.size() + 1)
                        .build());
            }
        }
        return rows;
    }
}
