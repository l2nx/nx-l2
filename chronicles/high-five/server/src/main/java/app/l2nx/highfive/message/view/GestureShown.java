/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** @param gesture the number the client knows it by, different for each kind of creature */
@Builder(toBuilder = true)
public record GestureShown(int handle, int gesture) implements ViewEvent {}
