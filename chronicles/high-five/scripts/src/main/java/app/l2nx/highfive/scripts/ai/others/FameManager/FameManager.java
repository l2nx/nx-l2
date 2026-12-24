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
package app.l2nx.highfive.scripts.ai.others.FameManager;

import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * Rapidus and Scipio take fame for a murder forgotten or for the reputation of a clan.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class FameManager implements Script {
    private static final int RAPIDUS = 36479;
    private static final int SCIPIO = 36480;
    private static final int MIN_LEVEL = 40;
    private static final int MIN_CLASS_LEVEL = 2;
    private static final int FAME_FOR_A_MURDER = 5_000;
    private static final int FAME_FOR_REPUTATION = 1_000;
    private static final int REPUTATION = 50;
    private static final int MIN_CLAN_LEVEL = 5;

    private final ClanReputation reputation;

    @Override
    public void register(ScriptRegistration on) {
        registerManager(on, RAPIDUS);
        registerManager(on, SCIPIO);
    }

    private void registerManager(ScriptRegistration on, int manager) {
        on.npc(manager)
                .firstTalk(FameManager::welcome)
                // The page of Scipio links to that of Rapidus.
                .pages("36479-02.html", manager + "-07.html")
                .link("decreasePk", FameManager::forgetAMurder)
                .link("clanRep", this::buyReputation);
    }

    private static void welcome(Talk talk) {
        final boolean isKnown = isGrown(talk.player()) && (Fame.of(talk.player()) > 0);
        talk.open(talk.npc().getId() + (isKnown ? ".html" : "-01.html"));
    }

    private static boolean isGrown(Player player) {
        return (player.getLevel() >= MIN_LEVEL) && (player.getPlayerClass().level() >= MIN_CLASS_LEVEL);
    }

    private static void forgetAMurder(Click click) {
        final Player player = click.player();
        if (Kills.murders(player) == 0) {
            click.open(click.npc().getId() + "-05.html");
        } else if (isGrown(player) && (Fame.of(player) >= FAME_FOR_A_MURDER)) {
            Kills.buyOffMurder(player, FAME_FOR_A_MURDER);
            click.open(click.npc().getId() + "-06.html");
        } else {
            click.open(click.npc().getId() + "-01.html");
        }
    }

    private void buyReputation(Click click) {
        final Player player = click.player();
        final Clan clan = player.getClan();
        if ((clan == null) || (clan.getLevel() < MIN_CLAN_LEVEL)) {
            click.open(click.npc().getId() + "-03.html");
        } else if (isGrown(player) && reputation.buyWithFame(player, FAME_FOR_REPUTATION, REPUTATION)) {
            player.tell(MessageKey.YOU_HAVE_ACQUIRED_50_CLAN_FAME_POINTS);
            click.open(click.npc().getId() + "-04.html");
        } else {
            click.open(click.npc().getId() + "-01.html");
        }
    }
}
