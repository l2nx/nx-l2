/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;

/** @param file the name of a file in the client's {@code music} folder; its other sounds are a different kind of sound */
public record MusicPlayed(String file) implements ViewEvent, CrowdEvent {
    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
