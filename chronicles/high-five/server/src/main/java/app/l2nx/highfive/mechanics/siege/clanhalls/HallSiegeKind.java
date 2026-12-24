/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import java.time.Duration;
import lombok.Builder;

/**
 * What the sieges of one clan hall have of their own, apart from the fight.
 *
 * @param leastClans with fewer the siege is called off
 * @param leastTimeToGoOn with less left after a restart nobody could win any more: the siege is over then
 * @param readyAfterRestart how long the clans have to come back before the fight begins anew
 * @param gatesCanBeAttacked by the clans that take part
 * @param onlyAtNight a siege whose hour comes by day of the game waits for midnight
 * @param contest the clans compete and do not fight each other: no guards come, and the siege zone stays at peace
 * @param gathering {@code null} when the fight begins at once
 */
@Builder(toBuilder = true)
public record HallSiegeKind(
        OwnerInSiege owner,
        int leastClans,
        Duration leastTimeToGoOn,
        Duration readyAfterRestart,
        boolean gatesCanBeAttacked,
        boolean onlyAtNight,
        boolean contest,
        Gathering gathering) {
    /** The hall is stormed, and goes to who fells its lord. */
    public static final HallSiegeKind STORM = builder()
            .owner(OwnerInSiege.LEAVES_THE_HALL)
            .leastClans(1)
            .leastTimeToGoOn(Duration.ZERO)
            .readyAfterRestart(Duration.ZERO)
            .gatesCanBeAttacked(true)
            .build();
}
