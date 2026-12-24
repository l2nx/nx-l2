/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The consultation is over: the client asks what the player thinks of it. */
public record PetitionRatingAsked() implements ViewEvent {
    public static final PetitionRatingAsked INSTANCE = new PetitionRatingAsked();
}
