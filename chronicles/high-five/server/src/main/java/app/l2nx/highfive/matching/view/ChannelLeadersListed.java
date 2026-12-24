/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** Who leads the parties of the channel whose room the viewer is in. */
public record ChannelLeadersListed(List<String> names) implements ViewEvent {
    public ChannelLeadersListed {
        names = List.copyOf(names);
    }
}
