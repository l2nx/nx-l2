/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.command.ServiceCommandHandler;
import app.l2nx.highfive.login.LoginPort;
import app.l2nx.highfive.login.repository.LoginCommandRepository;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CommandAppliedHandler implements ServiceCommandHandler<CommandApplied> {
    private final LoginPort port;
    private final LoginCommandRepository commands;
    private final BackgroundQueries queries;

    /**
     * A row a failed delete leaves is resent at the next start; the login server only confirms it again.
     */
    @Override
    public void handle(CommandApplied applied) {
        final UUID commandId = applied.commandId();
        port.commandApplied(commandId);
        queries.run(
                () -> {
                    commands.deleteByCommandId(commandId);
                    return commandId;
                },
                WorldPartition::offer,
                deleted -> {},
                failure -> log.warn("Couldn't delete the applied login command {}.", commandId, failure));
    }
}
