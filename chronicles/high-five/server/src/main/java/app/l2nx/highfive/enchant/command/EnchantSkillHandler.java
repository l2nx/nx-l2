/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.enchant.SkillEnchants;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class EnchantSkillHandler implements ContextCommandHandler<Player, EnchantSkill> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, EnchantSkill command) {
        if ((command.kind() == null) || !player.getClient().getFloodProtectors().admits(PacketLimit.PLAYER_ACTION)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        SkillEnchants.enchant(player, command.kind(), command.skillId(), command.level());
    }
}
