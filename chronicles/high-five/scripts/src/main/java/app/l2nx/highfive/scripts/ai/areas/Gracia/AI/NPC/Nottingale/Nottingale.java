/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Nottingale;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import app.l2nx.highfive.vehicle.AirShipManager;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Nottingale marks the sights of Gracia on the map of whoever can fly there.
 *
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Nottingale implements Script {
    private static final int NOTTINGALE = 32627;
    private static final Location LEKON = new Location(-184545, 243120, 1581);
    private static final Map<String, Location> PLACES = Map.of(
            "32627-05.html", new Location(-192361, 254528, 3598),
            "32627-06.html", new Location(-174600, 219711, 4424),
            "32627-07.html", new Location(-181989, 208968, 4424),
            "32627-08.html", new Location(-252898, 235845, 5343),
            "32627-09.html", new Location(-212819, 209813, 4288),
            "32627-10.html", new Location(-246899, 251918, 4352));

    private final Quests quests;
    private final AirShipManager airShips;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks nottingale = on.npc(NOTTINGALE)
                .firstTalk("32627.html")
                .link("32627-02.html", ofAFlyer("32627-02.html"))
                .link("32627-03.html", ofAFlyer("32627-03.html"))
                .link("32627-04.html", ofAFlyer("32627-04.html"));
        PLACES.forEach((page, place) -> nottingale.link(page, click -> {
            Radar.mark(click.player(), place.getX(), place.getY(), place.getZ());
            click.open(page);
        }));
    }

    private Consumer<Click> ofAFlyer(String page) {
        return click -> {
            if (canFly(click.player())) {
                click.open(page);
            } else {
                Radar.flag(click.player(), LEKON.getX(), LEKON.getY(), LEKON.getZ());
                click.open("32627-01.html");
            }
        };
    }

    private boolean canFly(Player player) {
        return maySummonAnAirShip(player)
                || quests.of(player, Q10273_GoodDayToFly.class).isCompleted();
    }

    private boolean maySummonAnAirShip(Player player) {
        return (player.getClan() != null)
                && player.hasAccess(ClanAccess.ACCESS_AIRSHIP)
                && airShips.hasAirShipLicense(player.getClanId())
                && !airShips.hasAirShip(player.getClanId());
    }
}
