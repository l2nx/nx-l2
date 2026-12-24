/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.Mockito.mock;

import app.l2nx.highfive.script.repository.ServerScriptValueRepository;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

/** Lets a script under test keep its {@link ServerValue}s, though nothing is stored. */
public final class ServerValuesFixture {
    private ServerValuesFixture() {}

    /** From here on every value of the server is 0 until the script sets it. */
    public static void startEmpty() {
        new ServerValues(mock(ServerScriptValueRepository.class), mock(JdbcAggregateOperations.class));
    }
}
