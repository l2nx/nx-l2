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
package app.l2nx.highfive.scripts.features.SkillTransfer;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.AuditLog;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.skill.SkillCheckSettings;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;

/**
 * Skill Transfer feature.
 * @author Zoey76
 */
public class SkillTransfer extends Script {
    private static final ItemHolder[] PORMANDERS = {
        // Cardinal (97)
        new ItemHolder(15307, 1),
        // Eva's Saint (105)
        new ItemHolder(15308, 1),
        // Shillen Saint (112)
        new ItemHolder(15309, 4)
    };

    /** Whether the class got its pomanders, in the order above: once, until the profession is cancelled. */
    private static final CharacterValue[] GIVEN = {
        CharacterValue.named("SkillTransfer", "givenToCardinal"),
        CharacterValue.named("SkillTransfer", "givenToEvaSaint"),
        CharacterValue.named("SkillTransfer", "givenToShillienSaint")
    };

    private SkillTransfer() {
        setPlayerProfessionChangeId(this::onProfessionChange);
        setPlayerProfessionCancelId(this::onProfessionCancel);
        setOnEnterWorld(true);
    }

    public void onProfessionChange(OnPlayerProfessionChange event) {
        final Player player = event.player();
        final int index = getTransferClassIndex(player);
        if (index < 0) {
            return;
        }

        if (GIVEN[index].of(player) == 0) {
            GIVEN[index].set(player, 1);
            giveItems(player, PORMANDERS[index]);
        }
    }

    public void onProfessionCancel(OnPlayerProfessionCancel event) {
        final PlayerClass playerClass = PlayerClass.getPlayerClass(event.classId());
        final int index = getTransferClassIndex(playerClass);

        // is a transfer class
        if (index < 0) {
            return;
        }

        final int pomanderId = PORMANDERS[index].getId();

        // remove unsused HolyPomander
        final Player player = event.player();
        final PlayerInventory inv = player.getInventory();
        for (Item itemI : inv.getAllItemsByItemId(pomanderId)) {
            ItemTransfers.take(ItemProcessType.DESTROY, player, itemI, itemI.getCount(), null);
        }

        GIVEN[index].set(player, 0);
    }

    @Override
    public void onEnterWorld(Player player) {
        final SkillCheckSettings settings = GameSettings.SKILL_CHECK.get();
        if (settings.enabled() && (!player.isGM() || settings.gameMasters())) {
            final int index = getTransferClassIndex(player);
            if (index < 0) {
                return;
            }

            long count = PORMANDERS[index].getCount()
                    - player.getInventory().getInventoryItemCount(PORMANDERS[index].getId(), -1, false);
            for (Skill sk : Skills.from(player, SkillSource.LEARNED).values()) {
                for (SkillLearn s : SkillTreeData.getInstance()
                        .getTransferSkillTree(player.getPlayerClass())
                        .values()) {
                    if (s.getSkillId() == sk.getId()) {
                        count--;
                        if (count < 0) {
                            final String className = ClassListData.getInstance()
                                    .getClass(player.getPlayerClass())
                                    .className();
                            final String found = player + " has too many transfered skills or items, skill:"
                                    + s.getName() + " (" + sk.getId() + "/" + sk.getLevel() + "), class:" + className;
                            AuditLog.found(player, found);
                            GmListTable.getInstance().broadcastMessageToGMs(found);
                            if (settings.takesAway()) {
                                LearnedSkills.forget(player, sk.getId());
                            }
                        }
                    }
                }
            }

            // SkillTransfer or HolyPomander missing
            ItemTransfers.give(ItemProcessType.COMPENSATE, player, PORMANDERS[index].getId(), count, null);
        }
    }

    private static int getTransferClassIndex(Player player) {
        return getTransferClassIndex(player.getPlayerClass());
    }

    private static int getTransferClassIndex(PlayerClass playerClass) {
        switch (playerClass) {
            case CARDINAL: {
                return 0;
            }
            case EVA_SAINT: {
                return 1;
            }
            case SHILLIEN_SAINT: {
                return 2;
            }
            default: {
                return -1;
            }
        }
    }

    public static void main(String[] args) {
        new SkillTransfer();
    }
}
