/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.MessageKey;

/** A harbour says when a boat comes or leaves. */
public record VoyageAnnounced(MessageKey line) implements ViewEvent {}
