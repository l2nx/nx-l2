/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param mapping the bytes the client saved, {@code null} for none */
public record KeyMappingLoaded(byte[] mapping) implements ViewEvent {}
