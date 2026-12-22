/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** A voice of the tutorial. The place is that of the listener. */
public record VoicePlayed(String file, int x, int y, int z) implements ViewEvent {}
