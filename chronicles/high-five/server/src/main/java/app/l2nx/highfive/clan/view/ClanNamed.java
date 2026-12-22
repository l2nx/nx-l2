/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param allianceName {@code null} without an alliance */
public record ClanNamed(int clanHandle, String name, String allianceName) implements ViewEvent {}
