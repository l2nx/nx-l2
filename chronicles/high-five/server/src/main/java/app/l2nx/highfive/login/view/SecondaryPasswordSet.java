/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param accepted {@code false} for one that is not six to eight digits, or too easy to guess */
public record SecondaryPasswordSet(boolean accepted) implements ViewEvent {}
