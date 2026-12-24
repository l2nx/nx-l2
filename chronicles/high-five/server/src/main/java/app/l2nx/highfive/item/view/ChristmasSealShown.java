/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The window with the pictures of a Christmas item. */
public record ChristmasSealShown(int itemTemplateId) implements ViewEvent {}
