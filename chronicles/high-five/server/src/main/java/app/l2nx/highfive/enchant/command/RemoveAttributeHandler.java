/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.enchant.Attributes;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class RemoveAttributeHandler implements ContextCommandHandler<Player, RemoveAttribute> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, RemoveAttribute command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!NpcServices.admits(player, NpcService.ATTRIBUTE_RELEASE)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        Attributes.remove(player, command.itemHandle(), command.attribute());
    }
}
