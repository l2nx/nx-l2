/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param itemHandle what a colour costs */
public record TitleColorsOffered(int itemHandle) implements ViewEvent {}
