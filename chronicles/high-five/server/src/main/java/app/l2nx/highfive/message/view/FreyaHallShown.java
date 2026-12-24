/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The hall of Freya looks whole or destroyed: a part of the map only the client has. */
public record FreyaHallShown(boolean destroyed) implements ViewEvent {}
