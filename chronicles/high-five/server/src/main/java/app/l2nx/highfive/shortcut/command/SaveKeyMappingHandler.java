/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shortcut.KeyMappings;
import app.l2nx.logging.RateLimitedLog;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SaveKeyMappingHandler implements ContextCommandHandler<Player, SaveKeyMapping> {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private final KeyMappings keyMappings;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SaveKeyMapping command) {
        if (command.mapping().length > KeyMappings.MAX_BYTES) {
            if (RATE.tryAcquire("key-mapping")) {
                log.warn("Refused a key mapping of {} bytes from {}", command.mapping().length, player);
            }
            return;
        }
        keyMappings.store(player, command.format(), command.mapping());
    }
}
