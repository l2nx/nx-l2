/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/**
 * An item falls to the ground before the eyes of the viewer; who comes later gets {@link GroundItemShown}.
 *
 * @param fromHandle who leaves it or puts it down
 */
public record GroundItemFell(int fromHandle, GroundItemShown item) implements ViewEvent {}
