/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

/**
 * What the last war has brought a player.
 *
 * @param castleId of the territory they fought for
 * @param castle its name
 * @param badges 0 for who did too little
 */
public record WarReward(int castleId, String castle, int badges) {}
