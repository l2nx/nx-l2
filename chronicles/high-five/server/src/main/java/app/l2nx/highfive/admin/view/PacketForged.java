/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;

/**
 * A packet a game master has put together by hand, to see what the client makes of it.
 *
 * @param protocol of the clients it is meant for: any other would misread it
 * @param body all of it, from the opcode on
 */
public record PacketForged(String protocol, byte[] body) implements CrowdViewEvent {
    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
