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
package app.l2nx.highfive.scripts.ai.others.CastleMercenaryManager;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * The mercenary managers sell the lords of a castle the guards of its sieges.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class CastleMercenaryManager implements Script {
    private static final int[] MANAGERS = {
        35102, // Greenspan
        35144, // Sanford
        35186, // Arvid
        35228, // Morrison
        35276, // Eldon
        35318, // Solinus
        35365, // Rowell
        35511, // Gompus
        35557, // Kendrew
    };

    private static final int ADEN = 5;
    private static final int RUNE = 8;

    /** As many as the pages link to. */
    private static final int BUY_LISTS = 6;

    /** The name of the castle on the client is this and its id. */
    private static final int FIRST_FEUD_NAME = 1001000;

    private final Shops shops;
    private final SevenSigns sevenSigns;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks managers = on.npc(MANAGERS)
                .firstTalk(talk -> talk.open(welcomePage(talk.player(), talk.npc())))
                .pages("mercmanager-01.html")
                .link("main", this::welcomeAgain)
                .link("limit", this::showLimit);
        IntStream.rangeClosed(1, BUY_LISTS)
                .forEach(number -> managers.link("buy " + number, click -> buy(click, number)));
    }

    private String welcomePage(Player player, Npc npc) {
        if (!ShopTerms.MERCENARIES.admit(player, npc)) {
            return "mercmanager-no.html";
        }
        if (npc.getCastle().getSiege().isInProgress()) {
            return "mercmanager-siege.html";
        }
        return switch (sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE)) {
            case SevenSigns.CABAL_DUSK -> "mercmanager-dusk.html";
            case SevenSigns.CABAL_DAWN -> "mercmanager-dawn.html";
            default -> "mercmanager.html";
        };
    }

    private void welcomeAgain(Click click) {
        click.open(welcomePage(click.player(), click.npc()));
    }

    private void showLimit(Click click) {
        final Castle castle = click.npc().getCastle();
        final String page = switch (castle.getResidenceId()) {
            case ADEN -> "mercmanager-aden-limit.html";
            case RUNE -> "mercmanager-rune-limit.html";
            default -> "mercmanager-limit.html";
        };
        click.open(page, Map.of("feud_name", String.valueOf(FIRST_FEUD_NAME + castle.getResidenceId())));
    }

    private void buy(Click click, int number) {
        if (!sevenSigns.isSealValidationPeriod()) {
            click.open("mercmanager-ssq.html");
            return;
        }
        // The id of a list is the id of its NPC followed by the number of the link.
        final int list = (click.npc().getId() * 10) + number;
        if (!shops.open((Merchant) click.npc(), click.player(), list, ShopTerms.MERCENARIES)) {
            welcomeAgain(click);
        }
    }
}
