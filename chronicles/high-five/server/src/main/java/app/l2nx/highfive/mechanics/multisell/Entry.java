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

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

/**
 * @author DS
 */
@Getter
public class Entry {
    private final int entryId;
    private final List<Ingredient> products = new ArrayList<>();
    private final List<Ingredient> ingredients = new ArrayList<>();

    public Entry(int entryId) {
        this.entryId = entryId;
    }

    public void addProduct(Ingredient product) {
        products.add(product);
    }

    public void addIngredient(Ingredient ingredient) {
        ingredients.add(ingredient);
    }
}
