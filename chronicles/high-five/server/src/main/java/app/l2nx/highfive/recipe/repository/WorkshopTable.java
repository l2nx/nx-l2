/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.repository;

import app.l2nx.highfive.config.PlayerConfig;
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
        return PlayerConfig.STORE_RECIPE_SHOPLIST ? offers.findAllByCharacterIds(characterIds) : List.of();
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
        if (PlayerConfig.STORE_RECIPE_SHOPLIST) {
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
