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
package app.l2nx.highfive.scripts.ai.others.FortressSiegeManager;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.siege.FortSiegeManager;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * @author St3eT
 */
@RequiredArgsConstructor
public final class FortressSiegeManager implements Script {
    private static final int[] MERCHANTS = {
        35659, // Shanty Fortress
        35690, // Southern Fortress
        35728, // Hive Fortress
        35759, // Valley Fortress
        35797, // Ivory Fortress
        35828, // Narsell Fortress
        35859, // Bayou Fortress
        35897, // White Sands Fortress
        35928, // Borderland Fortress
        35966, // Swamp Fortress
        36004, // Archaic Fortress
        36035, // Floran Fortress
        36073, // Cloud Mountain
        36111, // Tanor Fortress
        36142, // Dragonspine Fortress
        36173, // Antharas's Fortress
        36211, // Western Fortress
        36249, // Hunter's Fortress
        36287, // Aaru Fortress
        36318, // Demon Fortress
        36356, // Monastic Fortress
    };

    private static final int BOUND_TO_THE_CASTLE = 2;

    private static final int REBELS_ARE_NEAR_SECONDS = 7_200;

    private static final int NOT_ENOUGH_ADENA = 1;
    private static final int NOT_THE_TIME = 2;
    private static final int SIGNED_UP_ALREADY = 3;
    private static final int SIGNED_UP = 4;

    private final FortSiegeManager sieges;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MERCHANTS)
                .firstTalk(this::welcome)
                .pages(
                        "FortressSiegeManager-11.html",
                        "FortressSiegeManager-13.html",
                        "FortressSiegeManager-14.html",
                        "FortressSiegeManager-15.html",
                        "FortressSiegeManager-16.html")
                .link("warInfo", this::tellOfTheClients)
                .link("register", this::register)
                .link("cancel", this::cancel);
    }

    private void welcome(Talk talk) {
        final Clan owner = talk.npc().getFort().getOwnerClan();
        if (owner == null) {
            talk.open("FortressSiegeManager.html");
        } else {
            talk.open("FortressSiegeManager-01.html", Map.of("clanName", owner.getName()));
        }
    }

    private void tellOfTheClients(Click click) {
        final boolean nobody =
                click.npc().getFort().getSiege().getAttackerClans().isEmpty();
        click.open(nobody ? "FortressSiegeManager-20.html" : "FortressSiegeManager-21.html");
    }

    private void register(Click click) {
        if (isTurnedAway(click)) {
            return;
        }
        final String refusal = refusalOf(click.player().getClan(), click.npc());
        if (refusal == null) {
            signUp(click);
        } else {
            click.open(refusal);
        }
    }

    private void cancel(Click click) {
        if (isTurnedAway(click)) {
            return;
        }
        final Clan clan = click.player().getClan();
        final Fort fortress = click.npc().getFort();
        if (sieges.checkIsRegistered(clan, fortress.getResidenceId())) {
            fortress.getSiege().removeAttacker(clan);
            click.open("FortressSiegeManager-08.html");
        } else {
            click.open("FortressSiegeManager-09.html");
        }
    }

    /** Opens the page with the reason when it returns {@code true}. */
    private static boolean isTurnedAway(Click click) {
        final Player player = click.player();
        final Clan clan = player.getClan();
        final Fort fortress = click.npc().getFort();
        if (clan == null) {
            click.open("FortressSiegeManager-02.html");
        } else if (clan.getFortId() == fortress.getResidenceId()) {
            click.open(
                    "FortressSiegeManager-12.html",
                    Map.of("clanName", fortress.getOwnerClan().getName()));
        } else if (!player.hasAccess(ClanAccess.CASTLE_SIEGE)) {
            click.open("FortressSiegeManager-10.html");
        } else {
            return false;
        }
        return true;
    }

    /** @return the refusal page, {@code null} when no rule here refuses the clan */
    private String refusalOf(Clan clan, Npc merchant) {
        final Fort fortress = merchant.getFort();
        final int castleOfTheMerchant = merchant.getCastle().getResidenceId();
        final int castleOfTheClan = clan.getCastleId();
        if (clan.getLevel() < sieges.getSiegeClanMinLevel()) {
            return "FortressSiegeManager-04.html";
        }
        if ((castleOfTheClan == castleOfTheMerchant) && (fortress.getFortState() == BOUND_TO_THE_CASTLE)) {
            return "FortressSiegeManager-18.html";
        }
        if ((castleOfTheClan != 0) && (castleOfTheClan != castleOfTheMerchant) && sieges.canRegisterJustTerritory()) {
            return "FortressSiegeManager-17.html";
        }
        final int untilTheRebels = fortress.getTimeTillRebelArmy();
        return (untilTheRebels > 0) && (untilTheRebels <= REBELS_ARE_NEAR_SECONDS)
                ? "FortressSiegeManager-19.html"
                : null;
    }

    private static void signUp(Click click) {
        final Player player = click.player();
        final Fort fortress = click.npc().getFort();
        switch (fortress.getSiege().addAttacker(player, true)) {
            case NOT_ENOUGH_ADENA -> click.open("FortressSiegeManager-03.html");
            case NOT_THE_TIME -> click.open("FortressSiegeManager-07.html");
            case SIGNED_UP_ALREADY -> click.open("FortressSiegeManager-06.html");
            case SIGNED_UP -> {
                player.tell(MessageShown.builder(MessageKey.YOUR_CLAN_HAS_BEEN_REGISTERED_TO_S1_S_FORTRESS_BATTLE)
                        .text(fortress.getName())
                        .build());
                click.open("FortressSiegeManager-05.html");
            }
        }
    }
}
