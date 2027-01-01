/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.teleporter.TeleportLocation;
import org.junit.jupiter.api.Test;

class ChamberlainTeleportPlacesTest {
    private static final int BRASSEUR = 35226;
    private static final int FOREMAN_OF_IVORY = 35796;

    /** The last place of the page 35226-t2.html. */
    private static final int ANCIENT_BATTLEGROUND = 7;

    @Test
    void getLocation_shouldBeTheBattlegroundOfTheFortresses_forTheChamberlainOfOren() {
        final TeleporterData teleporters = TeleporterData.getInstance();
        final TeleportLocation expected = teleporters.getHolder(FOREMAN_OF_IVORY, "tel2").getLocations().stream()
                .filter(place -> place.getName().equals("Ancient Battleground"))
                .findFirst()
                .orElseThrow();

        final TeleportLocation actual = teleporters.getHolder(BRASSEUR, "OTHER").getLocation(ANCIENT_BATTLEGROUND);

        assertThat(actual.getName()).isEqualTo(expected.getName());
        assertThat(actual).isEqualTo(expected);
    }
}
