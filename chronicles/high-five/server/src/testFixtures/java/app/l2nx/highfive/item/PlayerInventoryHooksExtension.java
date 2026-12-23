/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.ItemSkillGrants;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.List;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;

/** The slices behind the inventory of a player as the server has them, for a test in which a player wears something. */
public final class PlayerInventoryHooksExtension implements BeforeAllCallback, AfterAllCallback {
    private static final Namespace NAMESPACE = Namespace.create(PlayerInventoryHooksExtension.class);

    @Override
    public void beforeAll(ExtensionContext context) {
        context.getStore(NAMESPACE).put(context.getUniqueId(), PlayerInventoryHooks.current());
        new PlayerInventoryHooks(
                        List.of(new Shortcuts(), new EnchantWindows(), new PrivateStores()), new ItemSkillGrants())
                .install(null);
    }

    @Override
    public void afterAll(ExtensionContext context) {
        context.getStore(NAMESPACE)
                .remove(context.getUniqueId(), PlayerInventoryHooks.class)
                .install(null);
    }
}
