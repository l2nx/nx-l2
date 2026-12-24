/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The hennas of a player a game master looks at. */
public record HennasInspected(HennasShown hennas) implements ViewEvent {}
