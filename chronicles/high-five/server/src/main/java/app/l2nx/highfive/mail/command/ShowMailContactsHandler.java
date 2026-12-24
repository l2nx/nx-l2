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
import app.l2nx.highfive.mail.view.MailContactsShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowMailContactsHandler implements ContextCommandHandler<Player, ShowMailContacts> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowMailContacts command) {
        if (WorldMail.getInstance().enabled()) {
            player.tell(new MailContactsShown(ContactList.of(player).getAllContacts()));
        }
    }
}
