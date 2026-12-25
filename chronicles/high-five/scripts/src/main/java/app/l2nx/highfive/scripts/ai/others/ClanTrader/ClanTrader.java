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
package app.l2nx.highfive.scripts.ai.others.ClanTrader;

import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * Mulia and Ilia give a clan reputation for the rewards of its sieges.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class ClanTrader implements Script {
    private static final int MULIA = 32024;
    private static final int ILIA = 32025;
    private static final int BLOOD_ALLIANCE = 9911;
    private static final int BLOOD_OATH = 9910;
    private static final int KNIGHTS_EPAULETTE = 9912;
    /** Below it a clan has no reputation. */
    private static final int MIN_CLAN_LEVEL = 5;

    private final ClanReputation reputation;

    @Override
    public void register(ScriptRegistration on) {
        registerTrader(on, MULIA);
        registerTrader(on, ILIA);
    }

    private void registerTrader(ScriptRegistration on, int trader) {
        on.npc(trader)
                .firstTalk(ClanTrader::welcome)
                .pages(trader + ".html")
                .link("repinfo", ClanTrader::tellOfReputation)
                .link(
                        "exchange-ba",
                        click -> exchange(
                                click,
                                BLOOD_ALLIANCE,
                                1,
                                GameSettings.CLAN.get().reputation().bloodAlliance()))
                .link(
                        "exchange-bo",
                        click -> exchange(
                                click,
                                BLOOD_OATH,
                                10,
                                GameSettings.CLAN.get().reputation().tenBloodOaths()))
                .link(
                        "exchange-ke",
                        click -> exchange(
                                click,
                                KNIGHTS_EPAULETTE,
                                100,
                                GameSettings.CLAN.get().reputation().hundredEpaulettes()));
    }

    private static void welcome(Talk talk) {
        final String page = talk.player().hasAccess(ClanAccess.MEMBER_FAME) ? ".html" : "-01.html";
        talk.open(talk.npc().getId() + page);
    }

    private static void tellOfReputation(Click click) {
        final Clan clan = click.player().getClan();
        final boolean mayHaveIt = (clan != null) && (clan.getLevel() >= MIN_CLAN_LEVEL);
        click.open(click.npc().getId() + (mayHaveIt ? "-02.html" : "-05.html"));
    }

    private void exchange(Click click, int item, int count, int points) {
        if (!reputation.buyWithItems(click.player(), item, count, points)) {
            click.open(click.npc().getId() + "-03.html");
            return;
        }
        click.player()
                .tell(MessageShown.builder(MessageKey.YOUR_CLAN_HAS_ADDED_1S_POINTS_TO_ITS_CLAN_REPUTATION_SCORE)
                        .number(points)
                        .build());
        click.open(click.npc().getId() + "-04.html");
    }
}
