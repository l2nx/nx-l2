/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol;

import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.Observation;

public interface SessionListener {
    /**
     * {@code STOPPED} before logout means a dropped connection. The acknowledgement of the intent that led here must
     * come first: a load bot closes on its final state and counts what is still pending as timed out.
     */
    void stateChanged(LoadBotState state);

    void observed(Observation observation);

    void acknowledged(IntentKind kind);

    /**
     * An answer matching no pending intent is dropped: its intent is gone, or it is a repeat nobody waits for.
     */
    void acknowledged(IntentKind kind, Object correlation);

    /** Refuses the oldest pending intent of {@code kind}: an error, not a latency sample. */
    void rejected(IntentKind kind);

    /**
     * The server has refused the last intent of {@code kind}, which may still be answered: in the middle of a hit or a cast
     * a walk is refused and begun later. Without an answer in time it counts as rejected, not as a timeout.
     */
    default void refused(IntentKind kind) {}

    void failed(Throwable cause);

    /** Where the client has just told the server that its character is. */
    default void placeReported(Position place) {}

    /** One inbound frame was handled, {@code nanos} after {@code channelRead} of the bytes that carried it. */
    default void frameHandled(long nanos) {}

    /**
     * The server list arrived {@code nanos} after {@code RequestServerList} went out; {@code counted} when it carried
     * a character count for the load bot's game server.
     */
    default void serverListed(long nanos, boolean counted) {}
}
