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
package app.l2nx.highfive.scripts.ai.others.HealerTrainer;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.Skills;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The trainers of the healers teach them skills of the other healers for pomanders, and take these skills back for a fee.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class HealerTrainer implements Script {
    // @formatter:off
    private static final int[] TRAINERS = {
        30022, 30030, 30032, 30036, 30067, 30068, 30116, 30117, 30118, 30119,
        30144, 30145, 30188, 30194, 30293, 30330, 30375, 30377, 30464, 30473,
        30476, 30680, 30701, 30720, 30721, 30858, 30859, 30860, 30861, 30864,
        30906, 30908, 30912, 31280, 31281, 31287, 31329, 31330, 31335, 31969,
        31970, 31976, 32155, 32162
    };
    // @formatter:on

    private static final int HANELLIN = 30864;
    private static final int MIN_LEVEL = 76;
    private static final int MIN_CLASS_LEVEL = 3;
    private static final int POMANDER_OF_CARDINAL = 15307;
    private static final int POMANDER_OF_EVA_SAINT = 15308;
    private static final int POMANDER_OF_SHILLIEN_SAINT = 15309;

    private final Items items;
    private final SkillLearning learning;

    @Override
    public void register(ScriptRegistration on) {
        for (int trainer : TRAINERS) {
            on.npc(trainer).firstTalk(trainer + ".html");
        }
        on.npc(HANELLIN).pages("30864.html", "30864-1.html");
        on.npc(TRAINERS)
                .link("SkillTransfer", click -> click.open("main.html"))
                .link("SkillTransferLearn", this::teach)
                .link("SkillTransferCleanse", this::cleanse);
    }

    private void teach(Click click) {
        if (!teachesTheClass(click)) {
            click.open(click.npc().getId() + "-noteach.html");
        } else if (!isExperienced(click.player())) {
            click.open("learn-lowlevel.html");
        } else {
            learning.open(click.player(), SkillTreeKind.TRANSFER, click.npc());
        }
    }

    private void cleanse(Click click) {
        final Player player = click.player();
        if (!teachesTheClass(click) || !isExperienced(player)) {
            click.open("cleanse-no.html");
        } else if (player.getAdena() < GameSettings.SKILL_LEARNING.get().transferReset()) {
            player.tell(MessageKey.YOU_CANNOT_RESET_THE_SKILL_LINK_BECAUSE_THERE_IS_NOT_ENOUGH_ADENA);
        } else if (hasPomanderLeft(player)) {
            click.open("cleanse-no_skills.html");
        } else {
            takeSkillsBack(click);
        }
    }

    private void takeSkillsBack(Click click) {
        final Player player = click.player();
        final List<SkillLearn> learned = learning.transferSkills(player.getPlayerClass()).stream()
                .filter(skill -> isLearned(player, skill))
                .toList();
        if (learned.isEmpty()
                || !Items.charge(
                        ItemProcessType.FEE,
                        player,
                        Inventory.ADENA_ID,
                        GameSettings.SKILL_LEARNING.get().transferReset(),
                        click.npc())) {
            return;
        }

        for (SkillLearn skill : learned) {
            LearnedSkills.forget(player, skill.getSkillId());
            for (ItemHolder paid : skill.getRequiredItems()) {
                Items.grant(ItemProcessType.REFUND, player, paid.getId(), paid.getCount(), click.npc());
            }
        }
    }

    private static boolean teachesTheClass(Click click) {
        return click.npc().getTemplate().canTeach(click.player().getPlayerClass());
    }

    private static boolean isExperienced(Player player) {
        return (player.getLevel() >= MIN_LEVEL) && (player.getPlayerClass().level() >= MIN_CLASS_LEVEL);
    }

    /** The stance of an Inquisitor gives one of these skills too, and nobody has paid for that one. */
    private static boolean isLearned(Player player, SkillLearn skill) {
        return Skills.levelFrom(player, SkillSource.LEARNED, skill.getSkillId()) > 0;
    }

    /** Of the class in play. */
    private boolean hasPomanderLeft(Player player) {
        return switch (player.getPlayerClass()) {
            case CARDINAL -> items.has(player, POMANDER_OF_CARDINAL);
            case EVA_SAINT -> items.has(player, POMANDER_OF_EVA_SAINT);
            case SHILLIEN_SAINT -> items.has(player, POMANDER_OF_SHILLIEN_SAINT);
            default -> false;
        };
    }
}
