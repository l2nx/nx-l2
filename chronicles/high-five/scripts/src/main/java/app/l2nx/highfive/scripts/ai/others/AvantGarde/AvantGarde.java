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
package app.l2nx.highfive.scripts.ai.others.AvantGarde;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;
import lombok.RequiredArgsConstructor;

/**
 * Avant-Garde teaches transformations and the skills of certified subclasses, and cancels the certificates for a fee.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class AvantGarde implements Script {
    private static final int AVANT_GARDE = 32323;
    private static final int TRANSFORMATION_ITEMS = 32323001;
    private static final String NOT_BEFORE_THE_QUEST = "32323-04.html";
    private static final String ONLY_WITH_A_BOOK_IN_THE_MAIN_CLASS = "32323-08.html";
    private static final String NOT_ENOUGH_ADENA = "32323-08no.html";

    private final Items items;
    private final Multisells multisells;
    private final SkillLearning learning;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(AVANT_GARDE)
                .firstTalk("32323-01.html")
                .pages(
                        "32323-02.html",
                        "32323-02a.html",
                        "32323-02b.html",
                        "32323-02c.html",
                        "32323-05.html",
                        "32323-05a.html",
                        "32323-05no.html",
                        "32323-06.html",
                        "32323-06no.html")
                .link("LearnTransformationSkill", this::teachTransformations)
                .link("BuyTransformationItems", this::sellTransformationItems)
                .link("LearnSubClassSkill", this::teachCertifiedSkills)
                .link("CancelCertification", this::cancelCertificates);
    }

    private void teachTransformations(Click click) {
        if (SkillLearning.mayTransform(click.player())) {
            learning.open(click.player(), SkillTreeKind.TRANSFORM, click.npc());
        } else {
            click.open("32323-03.html");
        }
    }

    private void sellTransformationItems(Click click) {
        if (SkillLearning.mayTransform(click.player())) {
            multisells.open(click.npc(), click.player(), TRANSFORMATION_ITEMS);
        } else {
            click.open(NOT_BEFORE_THE_QUEST);
        }
    }

    private void teachCertifiedSkills(Click click) {
        final Player player = click.player();
        if (!SkillLearning.mayTransform(player)) {
            click.open(NOT_BEFORE_THE_QUEST);
        } else if (PlayerClasses.of(player).isSubclassInPlay()
                || Certificates.BOOKS.stream().noneMatch(book -> items.has(player, book))) {
            click.open(ONLY_WITH_A_BOOK_IN_THE_MAIN_CLASS);
        } else {
            learning.open(player, SkillTreeKind.SUBCLASS, click.npc());
        }
    }

    private void cancelCertificates(Click click) {
        final Player player = click.player();
        if (PlayerClasses.of(player).getAll().isEmpty()) {
            click.open("32323-07.html");
        } else if (PlayerClasses.of(player).isSubclassInPlay()) {
            click.open(ONLY_WITH_A_BOOK_IN_THE_MAIN_CLASS);
        } else if (Certificates.of(player).isEmpty()) {
            click.open("32323-10no.html");
        } else if (player.getAdena() < PlayerConfig.FEE_DELETE_SUBCLASS_SKILLS) {
            click.open(NOT_ENOUGH_ADENA);
        } else if (!Items.charge(
                ItemProcessType.FEE,
                player,
                Inventory.ADENA_ID,
                PlayerConfig.FEE_DELETE_SUBCLASS_SKILLS,
                click.npc())) {
            click.open(NOT_ENOUGH_ADENA);
        } else {
            Certificates.cancel(player, click.npc());
            click.open("32323-09no.html");
        }
    }
}
