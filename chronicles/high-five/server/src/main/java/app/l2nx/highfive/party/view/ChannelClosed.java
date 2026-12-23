/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The party of the player is in no command channel any more. */
public record ChannelClosed() implements ViewEvent {
    public static final ChannelClosed INSTANCE = new ChannelClosed();
}
