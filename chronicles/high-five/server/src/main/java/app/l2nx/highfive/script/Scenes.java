/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.Movie;
import app.l2nx.highfive.entity.actor.holders.player.MovieHolder;
import app.l2nx.highfive.entity.zone.ZoneType;
import java.util.List;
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

    /** @param look a number the model of the NPC knows; also who comes into view later sees the NPC like that */
    public void changeLook(Npc npc, int look) {
        npc.setDisplayEffect(look);
    }

    /** Nothing happens while the player is watching another one. */
    public void movie(Player player, Movie movie) {
        new MovieHolder(List.of(player), movie);
    }
}
