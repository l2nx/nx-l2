/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

/** Uses one item of the template in the inventory: puts it on, takes it off or drinks it. */
public record UseItem(int itemTemplateId) implements Intent {
    @Override
    public IntentKind kind() {
        return IntentKind.USE_ITEM;
    }

    @Override
    public Object correlation() {
        return itemTemplateId;
    }
}
