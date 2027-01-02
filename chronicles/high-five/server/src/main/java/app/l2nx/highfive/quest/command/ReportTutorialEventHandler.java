/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.quest.TutorialEventReported;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ReportTutorialEventHandler implements ContextCommandHandler<Player, ReportTutorialEvent> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ReportTutorialEvent command) {
        DomainEvents.publish(new TutorialEventReported(player, command.number()));
    }
}
