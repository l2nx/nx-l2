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

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionCancel;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;

/**
 * Skill Transfer feature.
 * @author Zoey76
 */
public class SkillTransfer extends Script {
    private static final String HOLY_POMANDER = "HOLY_POMANDER_";
    private static final ItemHolder[] PORMANDERS = {
        // Cardinal (97)
        new ItemHolder(15307, 1),
        // Eva's Saint (105)
        new ItemHolder(15308, 1),
        // Shillen Saint (112)
        new ItemHolder(15309, 4)
    };

    private SkillTransfer() {
        setPlayerProfessionChangeId(this::onProfessionChange);
        setPlayerProfessionCancelId(this::onProfessionCancel);
        setOnEnterWorld(GeneralConfig.SKILL_CHECK_ENABLE);
    }

    public void onProfessionChange(OnPlayerProfessionChange event) {
        final Player player = event.player();
        final int index = getTransferClassIndex(player);
        if (index < 0) {
            return;
        }

        final String name = HOLY_POMANDER + player.getPlayerClass().getId();
        if (!player.getVariables().getBoolean(name, false)) {
            player.getVariables().set(name, true);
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
            ItemTransfers.take(ItemProcessType.DESTROY, inv, itemI, itemI.getCount(), player, null);
        }

        // remove holy pomander variable
        final String name = HOLY_POMANDER + event.classId();
        player.getVariables().remove(name);
    }

    @Override
    public void onEnterWorld(Player player) {
        if (!player.isGM() || GeneralConfig.SKILL_CHECK_GM) {
            final int index = getTransferClassIndex(player);
            if (index < 0) {
                return;
            }

            long count = PORMANDERS[index].getCount()
                    - player.getInventory().getInventoryItemCount(PORMANDERS[index].getId(), -1, false);
            for (Skill sk : player.getAllSkills()) {
                for (SkillLearn s : SkillTreeData.getInstance()
                        .getTransferSkillTree(player.getPlayerClass())
                        .values()) {
                    if (s.getSkillId() == sk.getId()) {
                        // Holy Weapon allowed for Shilien Saint/Inquisitor stance
                        if ((sk.getId() == 1043) && (index == 2) && player.isInStance()) {
                            continue;
                        }

                        count--;
                        if (count < 0) {
                            final String className = ClassListData.getInstance()
                                    .getClass(player.getPlayerClass())
                                    .className();
                            PunishmentManager.handleIllegalPlayerAction(
                                    player,
                                    player + " has too many transfered skills or items, skill:" + s.getName() + " ("
                                            + sk.getId() + "/" + sk.getLevel() + "), class:" + className,
                                    IllegalActionPunishmentType.BROADCAST);
                            if (GeneralConfig.SKILL_CHECK_REMOVE) {
                                player.removeSkill(sk);
                            }
                        }
                    }
                }
            }

            // SkillTransfer or HolyPomander missing
            if (count > 0) {
                player.getInventory()
                        .addItem(ItemProcessType.COMPENSATE, PORMANDERS[index].getId(), count, player, null);
            }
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
