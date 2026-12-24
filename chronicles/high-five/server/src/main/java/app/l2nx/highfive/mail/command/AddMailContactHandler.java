/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.ContactList;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.mail.view.MailContactAdded;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AddMailContactHandler implements ContextCommandHandler<Player, AddMailContact> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AddMailContact command) {
        if (WorldMail.getInstance().enabled()) {
            final boolean added = ContactList.of(player).add(command.name());
            player.tell(new MailContactAdded(command.name(), added));
        }
    }
}
