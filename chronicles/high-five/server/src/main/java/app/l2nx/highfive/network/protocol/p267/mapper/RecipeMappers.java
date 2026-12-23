/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeBookItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeItemMakeInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopItemInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopManageList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopSellList;
import app.l2nx.highfive.recipe.view.CraftShown;
import app.l2nx.highfive.recipe.view.RecipeBookShown;
import app.l2nx.highfive.recipe.view.WorkshopCraftShown;
import app.l2nx.highfive.recipe.view.WorkshopEditorShown;
import app.l2nx.highfive.recipe.view.WorkshopShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class RecipeMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(RecipeBookShown.class, RecipeBookItemList::new),
                shared(CraftShown.class, RecipeItemMakeInfo::new),
                shared(WorkshopEditorShown.class, RecipeShopManageList::new),
                shared(WorkshopShown.class, RecipeShopSellList::new),
                shared(WorkshopCraftShown.class, RecipeShopItemInfo::new));
    }
}
