/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** How long a servitor stays, in milliseconds. */
public record ServitorTimeShown(int whole, int remaining) implements ViewEvent {}
