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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Lekon;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.vehicle.AirShipManager;
import lombok.RequiredArgsConstructor;

/**
 * Lekon gives the leader of a clan the licence for an air ship.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Lekon implements Script {
    private static final int LEKON = 32557;
    private static final int LICENCE = 13559;
    private static final int ENERGY_STAR_STONE = 13277;
    private static final int PRICE = 10;
    private static final int MIN_CLAN_LEVEL = 5;

    private final Items items;
    private final AirShipManager airShips;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(LEKON).firstTalk("32557.html").pages("32557-01.html").link("licence", this::sellALicence);
    }

    private void sellALicence(Click click) {
        final Player player = click.player();
        final Clan clan = player.getClan();
        if ((clan == null) || !player.isClanLeader() || (clan.getLevel() < MIN_CLAN_LEVEL)) {
            click.open("32557-02.html");
        } else if (items.has(player, LICENCE)) {
            click.open("32557-04.html");
        } else if (airShips.hasAirShipLicense(clan.getId())) {
            player.tell(MessageKey.THE_AIRSHIP_SUMMON_LICENSE_HAS_ALREADY_BEEN_ACQUIRED);
        } else if (items.exchange(player, Items.item(ENERGY_STAR_STONE, PRICE), Items.item(LICENCE, 1))
                == Exchanged.NOT_ENOUGH) {
            click.open("32557-03.html");
        }
    }
}
