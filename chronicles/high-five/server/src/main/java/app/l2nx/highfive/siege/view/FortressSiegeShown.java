/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param taken how many of the barracks are, {@code null} for a fortress whose commanders are not known */
public record FortressSiegeShown(int fortressId, int barracks, Integer taken) implements ViewEvent {}
