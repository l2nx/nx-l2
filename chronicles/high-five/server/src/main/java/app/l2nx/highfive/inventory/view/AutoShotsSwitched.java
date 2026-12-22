/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The automatic use of a kind of shots is on or off. */
public record AutoShotsSwitched(int itemTemplateId, boolean active) implements ViewEvent {}
