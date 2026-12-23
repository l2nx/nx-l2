/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The other characters of the account, for the player to choose one. */
public record FreightReceiversShown(List<Receiver> receivers) implements ViewEvent {
    public FreightReceiversShown {
        receivers = List.copyOf(receivers);
    }

    public record Receiver(int handle, String name) {}
}
