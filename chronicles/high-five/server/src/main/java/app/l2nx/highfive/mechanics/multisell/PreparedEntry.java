/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.mechanics.multisell;

import static app.l2nx.highfive.entity.itemcontainer.Inventory.ADENA_ID;

import app.l2nx.highfive.entity.item.instance.Item;
import java.util.ArrayList;
import lombok.Getter;

/**
 * @author DS
 */
public class PreparedEntry extends Entry {
    @Getter
    private long taxAmount = 0;

    @Getter
    private int shownItemHandle = 0;

    public PreparedEntry(Entry template, Item item, boolean applyTaxes, boolean maintainEnchantment, double taxRate) {
        entryId = template.getEntryId() * 100000;
        if (maintainEnchantment && (item != null)) {
            entryId += item.getEnchantLevel();
        }

        ItemInfo info = null;
        long adenaAmount = 0;
        ingredients = new ArrayList<>(template.getIngredients().size());
        for (Ingredient ing : template.getIngredients()) {
            if (ing.getItemId() == ADENA_ID) {
                // Tax ingredients added only if taxes enabled.
                if (ing.isTaxIngredient()) {
                    // if taxes are to be applied, modify/add the adena count based on the template adena/ancient adena
                    // count
                    if (applyTaxes) {
                        taxAmount += Math.round(ing.getItemCount() * taxRate);
                    }
                } else {
                    adenaAmount += ing.getItemCount();
                }

                // do not yet add this adena amount to the list as non-taxIngredient adena might be entered later (order
                // not guaranteed)
                continue;
            }

            if (maintainEnchantment && (item != null) && ing.isArmorOrWeapon()) {
                info = new ItemInfo(item);
                final Ingredient newIngredient = ing.getCopy();
                newIngredient.setItemInfo(info);
                ingredients.add(newIngredient);
                if (ing.getItemId() == item.getId()) {
                    shownItemHandle = item.getObjectId();
                }
            } else {
                ingredients.add(ing.getCopy());
            }
        }

        // now add the adena, if any.
        adenaAmount += taxAmount; // do not forget tax
        if (adenaAmount > 0) {
            ingredients.add(new Ingredient(ADENA_ID, adenaAmount, 0, false, false));
        }

        // now copy products
        products = new ArrayList<>(template.getProducts().size());
        for (Ingredient ing : template.getProducts()) {
            if (!ing.isStackable()) {
                stackable = false;
            }

            final Ingredient newProduct = ing.getCopy();
            if (maintainEnchantment && ing.isArmorOrWeapon()) {
                newProduct.setItemInfo(info);
            } else if (ing.isArmorOrWeapon() && (ing.getTemplate().getDefaultEnchantLevel() > 0)) {
                info = new ItemInfo(ing.getTemplate().getDefaultEnchantLevel());
                newProduct.setItemInfo(info);
            }

            products.add(newProduct);
        }
    }
}
