/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.enchant.Attributes;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class EnchantAttributeHandler implements ContextCommandHandler<Player, EnchantAttribute> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, EnchantAttribute command) {
        if (command.itemHandle() == EnchantAttribute.NO_ITEM) {
            Attributes.cancel(player);
        } else {
            Attributes.enchant(player, command.itemHandle(), command.attempts());
        }
    }
}
