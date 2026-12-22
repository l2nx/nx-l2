/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.zone.ZoneType;
import org.springframework.stereotype.Component;

/** Chooses who sees and hears what a script stages. */
@Component
public class Scenes {
    /** The players inside the zone at that moment. */
    public Scene in(ZoneType zone) {
        return new Scene(zone::getPlayersInside);
    }

    public Scene everywhere() {
        return new Scene(World::getPlayers);
    }
}
