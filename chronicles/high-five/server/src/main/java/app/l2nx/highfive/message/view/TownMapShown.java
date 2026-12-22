/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** @param x of the "you are here" mark on the texture, as {@code y} */
@Builder(toBuilder = true)
public record TownMapShown(String texture, int x, int y) implements ViewEvent {}
