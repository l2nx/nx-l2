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
package app.l2nx.highfive.scripts.ai.others.CastleCourtMagician;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.ai.others.Talismans;
import app.l2nx.highfive.scripts.handlers.skill.effects.CallPc;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The court magicians of the castles serve the clan that owns theirs: goods, talismans for epaulettes, squad skills and
 * the way through the Clan Gate to the leader.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class CastleCourtMagician implements Script {
    private static final int[] COURT_MAGICIANS = {
        35648, // Gludio
        35649, // Dion
        35650, // Giran
        35651, // Oren
        35652, // Aden
        35653, // Innadril
        35654, // Goddard
        35655, // Rune
        35656, // Schuttgart
    };

    private static final String WELCOME = "courtmagician.html";
    private static final String ONLY_FOR_THE_OWNERS = "courtmagician-01.html";
    private static final String ABOUT_TALISMANS = "courtmagician-03.html";

    private static final int CLAN_GATE = 3632;
    private static final SkillHolder DISPLAY_CLAN_GATE = new SkillHolder(5109, 1);

    private static final int KNIGHTS_EPAULETTE = 9912;
    private static final List<ItemHolder> PRICE_OF_A_TALISMAN = List.of(Items.item(KNIGHTS_EPAULETTE, 10));

    private final Items items;
    private final Multisells multisells;
    private final SkillLearning learning;
    private final Casting casting;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(COURT_MAGICIANS)
                .firstTalk(this::welcome)
                .link(WELCOME, forTheOwners(click -> click.open(WELCOME)))
                .link(ABOUT_TALISMANS, forTheOwners(click -> click.open(ABOUT_TALISMANS)))
                .link("multisell 90002001", forTheOwners(click -> openList(click, 90002001, false)))
                .link("multisell 90002002", forTheOwners(click -> openList(click, 90002002, false)))
                .link("multisell 90002003", forTheOwners(click -> openList(click, 90002003, false)))
                .link("exc_multisell 90002004", forTheOwners(click -> openList(click, 90002004, true)))
                .link("giveTalisman", forTheOwners(this::giveTalisman))
                .link("squadSkill", forTheOwners(this::teachSquads))
                .link("clanTeleport", forTheOwners(this::sendToTheLeader));
    }

    private void welcome(Talk talk) {
        talk.open(ShopTerms.COURT_MAGICIAN.admit(talk.player(), talk.npc()) ? WELCOME : ONLY_FOR_THE_OWNERS);
    }

    /** The castle or the clan may be lost while the page is open. */
    private static Consumer<Click> forTheOwners(Consumer<Click> handler) {
        return click -> {
            if (ShopTerms.COURT_MAGICIAN.admit(click.player(), click.npc())) {
                handler.accept(click);
            } else {
                click.open(ONLY_FOR_THE_OWNERS);
            }
        };
    }

    private void openList(Click click, int list, boolean onlyOwnItems) {
        multisells.open(click.npc(), click.player(), list, onlyOwnItems, ShopTerms.COURT_MAGICIAN);
    }

    private void giveTalisman(Click click) {
        final Player player = click.player();
        final Exchanged outcome = items.exchangeForOneOf(
                        player,
                        PRICE_OF_A_TALISMAN,
                        Talismans.OF_A_CASTLE,
                        () -> OptionalInt.of(Talismans.drawInACastle()))
                .outcome();
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "courtmagician-04.html" : "courtmagician-06.html");
        }
    }

    private void teachSquads(Click click) {
        if (click.player().hasAccess(ClanAccess.MEMBER_FAME)) {
            learning.open(click.player(), SkillTreeKind.SUBPLEDGE, click.npc());
        } else {
            click.open("courtmagician-05.html");
        }
    }

    private void sendToTheLeader(Click click) {
        final Player player = click.player();
        final Player leader = player.getClan().getLeaderPlayer();
        if ((leader == null) || !leader.isAffectedBySkill(CLAN_GATE)) {
            click.open("courtmagician-02.html");
            return;
        }

        // TODO: Custom one, retail does not check it but for sure lets check same conditions like when summon player by
        // skill.
        if (CallPc.checkSummonTargetStatus(player, leader)) {
            casting.cast(click.npc(), player, DISPLAY_CLAN_GATE);
            movements.teleportNear(player, leader.getLocation());
        }
    }
}
