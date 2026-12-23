/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

/** A party of a command channel. */
public record ChannelPartyView(String leaderName, int leaderHandle, int members) {}
