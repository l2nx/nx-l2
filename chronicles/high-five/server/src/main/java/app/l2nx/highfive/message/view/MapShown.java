/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * Opens the map of the world.
 *
 * @param map the item of the map; -1 for the one that was open last
 * @param sevenSignsPeriod which the client draws on it
 */
@Builder(toBuilder = true)
public record MapShown(int map, int sevenSignsPeriod) implements ViewEvent {}
