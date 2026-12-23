/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The leader of an alliance asks the player, who leads a clan, to join it. */
public record AllianceInvited(int inviterHandle, String inviterName, String allianceName) implements ViewEvent {}
