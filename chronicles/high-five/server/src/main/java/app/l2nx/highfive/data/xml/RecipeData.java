/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.data.holders.RecipeStatHolder;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * The Class RecipeData.
 * @author Zoey76
 */
@Slf4j
public class RecipeData implements IXmlReader {
    private Map<Integer, RecipeList> recipes = Map.of();
    private Map<Integer, RecipeList> loadingRecipes;

    /**
     * Instantiates a new recipe data.
     */
    protected RecipeData() {
        load();
    }

    @Override
    public void load() {
        loadingRecipes = new HashMap<>();
        parseDatapackFile("data/Recipes.xml");
        // A view, not Map.copyOf: getRecipeByItemId returns the first match, so order must not vary per JVM run.
        recipes = Collections.unmodifiableMap(loadingRecipes);
        loadingRecipes = null;
        log.info("Loaded {} recipes.", recipes.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        // TODO: Cleanup checks enforced by XSD.
        final List<RecipeHolder> recipePartList = new ArrayList<>();
        final List<RecipeStatHolder> recipeStatUseList = new ArrayList<>();
        final List<RecipeStatHolder> recipeAltStatChangeList = new ArrayList<>();
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                RECIPES_FILE:
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("item".equalsIgnoreCase(d.getNodeName())) {
                        recipePartList.clear();
                        recipeStatUseList.clear();
                        recipeAltStatChangeList.clear();
                        final NamedNodeMap attrs = d.getAttributes();
                        Node att;
                        int id = -1;
                        boolean haveRare = false;

                        att = attrs.getNamedItem("id");
                        if (att == null) {
                            log.error("Missing id for recipe item, skipping");
                            continue;
                        }

                        id = Integer.parseInt(att.getNodeValue());
                        final StatSet set = new StatSet();
                        set.set("id", id);

                        att = attrs.getNamedItem("recipeId");
                        if (att == null) {
                            log.error("Missing recipeId for recipe item id: {}, skipping", id);
                            continue;
                        }

                        set.set("recipeId", Integer.parseInt(att.getNodeValue()));

                        att = attrs.getNamedItem("name");
                        if (att == null) {
                            log.error("Missing name for recipe item id: {}, skipping", id);
                            continue;
                        }

                        set.set("recipeName", att.getNodeValue());

                        att = attrs.getNamedItem("craftLevel");
                        if (att == null) {
                            log.error("Missing level for recipe item id: {}, skipping", id);
                            continue;
                        }

                        set.set("craftLevel", Integer.parseInt(att.getNodeValue()));

                        att = attrs.getNamedItem("type");
                        if (att == null) {
                            log.error("Missing type for recipe item id: {}, skipping", id);
                            continue;
                        }

                        set.set("isDwarvenRecipe", att.getNodeValue().equalsIgnoreCase("dwarven"));

                        att = attrs.getNamedItem("successRate");
                        if (att == null) {
                            log.error("Missing successRate for recipe item id: {}, skipping", id);
                            continue;
                        }

                        set.set("successRate", Integer.parseInt(att.getNodeValue()));

                        for (Node c = d.getFirstChild(); c != null; c = c.getNextSibling()) {
                            if ("statUse".equalsIgnoreCase(c.getNodeName())) {
                                final String statName =
                                        c.getAttributes().getNamedItem("name").getNodeValue();
                                final int value = Integer.parseInt(
                                        c.getAttributes().getNamedItem("value").getNodeValue());
                                try {
                                    recipeStatUseList.add(new RecipeStatHolder(statName, value));
                                } catch (Exception e) {
                                    log.error("Error in StatUse parameter for recipe item id: {}, skipping", id);
                                    continue RECIPES_FILE;
                                }
                            } else if ("altStatChange".equalsIgnoreCase(c.getNodeName())) {
                                final String statName =
                                        c.getAttributes().getNamedItem("name").getNodeValue();
                                final int value = Integer.parseInt(
                                        c.getAttributes().getNamedItem("value").getNodeValue());
                                try {
                                    recipeAltStatChangeList.add(new RecipeStatHolder(statName, value));
                                } catch (Exception e) {
                                    log.error("Error in AltStatChange parameter for recipe item id: {}, skipping", id);
                                    continue RECIPES_FILE;
                                }
                            } else if ("ingredient".equalsIgnoreCase(c.getNodeName())) {
                                final int ingId = Integer.parseInt(
                                        c.getAttributes().getNamedItem("id").getNodeValue());
                                final int ingCount = Integer.parseInt(
                                        c.getAttributes().getNamedItem("count").getNodeValue());
                                recipePartList.add(RecipeHolder.builder()
                                        .itemId(ingId)
                                        .quantity(ingCount)
                                        .build());
                            } else if ("production".equalsIgnoreCase(c.getNodeName())) {
                                set.set(
                                        "itemId",
                                        Integer.parseInt(c.getAttributes()
                                                .getNamedItem("id")
                                                .getNodeValue()));
                                set.set(
                                        "count",
                                        Integer.parseInt(c.getAttributes()
                                                .getNamedItem("count")
                                                .getNodeValue()));
                            } else if ("productionRare".equalsIgnoreCase(c.getNodeName())) {
                                set.set(
                                        "rareItemId",
                                        Integer.parseInt(c.getAttributes()
                                                .getNamedItem("id")
                                                .getNodeValue()));
                                set.set(
                                        "rareCount",
                                        Integer.parseInt(c.getAttributes()
                                                .getNamedItem("count")
                                                .getNodeValue()));
                                set.set(
                                        "rarity",
                                        Integer.parseInt(c.getAttributes()
                                                .getNamedItem("rarity")
                                                .getNodeValue()));
                                haveRare = true;
                            }
                        }

                        final RecipeList recipeList = new RecipeList(set, haveRare);
                        for (RecipeHolder recipePart : recipePartList) {
                            recipeList.addRecipe(recipePart);
                        }

                        for (RecipeStatHolder recipeStatUse : recipeStatUseList) {
                            recipeList.addStatUse(recipeStatUse);
                        }

                        for (RecipeStatHolder recipeAltStatChange : recipeAltStatChangeList) {
                            recipeList.addAltStatChange(recipeAltStatChange);
                        }

                        loadingRecipes.put(id, recipeList);
                    }
                }
            }
        }
    }

    /**
     * Gets the recipe list.
     * @param listId the list id
     * @return the recipe list
     */
    public RecipeList getRecipeList(int listId) {
        return recipes.get(listId);
    }

    /**
     * Gets the recipe by item id.
     * @param itemId the item id
     * @return the recipe by item id
     */
    public RecipeList getRecipeByItemId(int itemId) {
        for (RecipeList find : recipes.values()) {
            if (find.getRecipeId() == itemId) {
                return find;
            }
        }

        return null;
    }

    /**
     * Gets the all item ids.
     * @return the all item ids
     */
    public int[] getAllItemIds() {
        final int[] idList = new int[recipes.size()];
        int i = 0;
        for (RecipeList rec : recipes.values()) {
            idList[i++] = rec.getRecipeId();
        }

        return idList;
    }

    /**
     * Gets the valid recipe list.
     * @param player the player
     * @param id the recipe list id
     * @return the valid recipe list
     */
    public RecipeList getValidRecipeList(Player player, int id) {
        final RecipeList recipeList = recipes.get(id);
        if ((recipeList == null) || (recipeList.getRecipes().length == 0)) {
            player.sendMessage(getClass().getSimpleName() + ": No recipe for: " + id);
            player.setCrafting(false);
            return null;
        }

        return recipeList;
    }

    public static RecipeData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final RecipeData INSTANCE = new RecipeData();
    }
}
