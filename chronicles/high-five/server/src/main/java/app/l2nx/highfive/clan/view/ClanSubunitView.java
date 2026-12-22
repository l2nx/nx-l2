/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

/** @param leaderName {@code null} for the academy and for a subunit nobody leads */
public record ClanSubunitView(int id, String name, String leaderName) {}
