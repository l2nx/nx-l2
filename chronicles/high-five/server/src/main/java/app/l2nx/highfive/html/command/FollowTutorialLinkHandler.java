/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.UntypedLinks;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class FollowTutorialLinkHandler implements ContextCommandHandler<Player, FollowTutorialLink> {
    private static final String CLOSE = "link close";

    private final UntypedLinks untyped;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, FollowTutorialLink command) {
        final String link = command.link();
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.FOLLOW_LINK)) {
            return;
        }

        if (link.equalsIgnoreCase(CLOSE)) {
            DialogWindows.closeTutorial(player);
        } else if (DialogWindows.follow(player, HtmlActionScope.TUTORIAL_HTML, link) != null) {
            untyped.followTutorial(player, link);
        }
    }
}
