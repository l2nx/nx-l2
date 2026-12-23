/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.PartySeekers;
import app.l2nx.highfive.matching.RoomWindows;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ListPartySeekersHandler implements ContextCommandHandler<Player, ListPartySeekers> {
    private final PartySeekers seekers;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ListPartySeekers command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            return;
        }
        player.tell(RoomWindows.seekers(
                seekers.page(command.page(), seeker -> (seeker != player) && isWanted(seeker, command))));
    }

    private static boolean isWanted(Player seeker, ListPartySeekers wanted) {
        return (seeker.getLevel() >= wanted.minLevel())
                && (seeker.getLevel() <= wanted.maxLevel())
                && (wanted.classIds().isEmpty()
                        || wanted.classIds().contains(PlayerClasses.of(seeker).getActive()))
                && ((wanted.name() == null) || Strings.CI.contains(seeker.getName(), wanted.name()));
    }
}
