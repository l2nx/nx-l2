/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import java.util.List;

public final class P557Benchmarks {
    private P557Benchmarks() {}

    /** The protocol with what a client sees of its bag and of crafting. */
    public static P557Adapter crafting(ItemData items) {
        return new P557Adapter(new P557Mappers(
                List.of(), List.of(new InventoryMappers(items, new P557Items(items)), new RecipeMappers())));
    }
}
