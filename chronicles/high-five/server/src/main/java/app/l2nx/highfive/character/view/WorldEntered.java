/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.time.ZonedDateTime;

/** @param serverTime in the zone of the server */
public record WorldEntered(ZonedDateTime serverTime) implements ViewEvent {}
