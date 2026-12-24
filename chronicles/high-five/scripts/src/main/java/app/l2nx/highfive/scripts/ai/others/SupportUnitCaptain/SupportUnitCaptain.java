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
package app.l2nx.highfive.scripts.ai.others.SupportUnitCaptain;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.ai.others.Talismans;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The support unit captains of the fortresses serve the clan that owns theirs: goods, talismans for epaulettes and squad
 * skills.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class SupportUnitCaptain implements Script {
    private static final int[] CAPTAINS = {
        35662, // Shanty Fortress
        35694, // Southern Fortress
        35731, // Hive Fortress
        35763, // Valley Fortress
        35800, // Ivory Fortress
        35831, // Narsell Fortress
        35863, // Bayou Fortress
        35900, // White Sands Fortress
        35932, // Borderland Fortress
        35970, // Swamp Fortress
        36007, // Archaic Fortress
        36039, // Floran Fortress
        36077, // Cloud Mountain
        36114, // Tanor Fortress
        36145, // Dragonspine Fortress
        36177, // Antharas's Fortress
        36215, // Western Fortress
        36253, // Hunter's Fortress
        36290, // Aaru Fortress
        36322, // Demon Fortress
        36360, // Monastic Fortress
    };

    private static final String WELCOME = "unitcaptain.html";
    private static final String ABOUT_TALISMANS = "unitcaptain-01.html";
    private static final String ONLY_FOR_THE_OWNERS = "unitcaptain-04.html";

    private static final int KNIGHTS_EPAULETTE = 9912;
    private static final List<ItemHolder> PRICE_OF_A_TALISMAN = List.of(Items.item(KNIGHTS_EPAULETTE, 10));

    private final Items items;
    private final Multisells multisells;
    private final SkillLearning learning;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(CAPTAINS)
                .firstTalk(this::welcome)
                .link(WELCOME, forTheOwners(click -> click.open(WELCOME)))
                .link(ABOUT_TALISMANS, forTheOwners(click -> click.open(ABOUT_TALISMANS)))
                .link("multisell 90001001", forTheOwners(click -> openList(click, 90001001, false)))
                .link("multisell 90001002", forTheOwners(click -> openList(click, 90001002, false)))
                .link("multisell 90001003", forTheOwners(click -> openList(click, 90001003, false)))
                .link("exc_multisell 90001004", forTheOwners(click -> openList(click, 90001004, true)))
                .link("giveTalisman", forTheOwners(this::giveTalisman))
                .link("squadSkill", forTheOwners(this::teachSquads));
    }

    private void welcome(Talk talk) {
        talk.open(ShopTerms.SUPPORT_UNIT_CAPTAIN.admit(talk.player(), talk.npc()) ? WELCOME : ONLY_FOR_THE_OWNERS);
    }

    /** The fortress or the clan may be lost while the page is open. */
    private static Consumer<Click> forTheOwners(Consumer<Click> handler) {
        return click -> {
            if (ShopTerms.SUPPORT_UNIT_CAPTAIN.admit(click.player(), click.npc())) {
                handler.accept(click);
            } else {
                click.open(ONLY_FOR_THE_OWNERS);
            }
        };
    }

    private void openList(Click click, int list, boolean onlyOwnItems) {
        multisells.open(click.npc(), click.player(), list, onlyOwnItems, ShopTerms.SUPPORT_UNIT_CAPTAIN);
    }

    private void giveTalisman(Click click) {
        final Player player = click.player();
        final Exchanged outcome = items.exchangeForOneOf(
                        player,
                        PRICE_OF_A_TALISMAN,
                        Talismans.OF_A_FORTRESS,
                        () -> OptionalInt.of(Talismans.drawInAFortress()))
                .outcome();
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "unitcaptain-02.html" : "unitcaptain-05.html");
        }
    }

    private void teachSquads(Click click) {
        if (click.player().hasAccess(ClanAccess.MEMBER_FAME)) {
            learning.open(click.player(), SkillTreeKind.SUBPLEDGE, click.npc());
        } else {
            click.open("unitcaptain-03.html");
        }
    }
}
