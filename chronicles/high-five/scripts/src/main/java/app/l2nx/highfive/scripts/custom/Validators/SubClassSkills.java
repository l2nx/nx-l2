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
package app.l2nx.highfive.scripts.custom.Validators;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.commons.lang3.ArrayUtils;

/**
 * Sub-class skills validator.<br>
 * TODO: Rewrite.
 * @author DS
 */
public class SubClassSkills extends Script {
    // arrays must be sorted
    // @formatter:off
    private static final int[] allCertSkillIds = {
        631, 632, 633, 634, 637, 638, 639, 640, 641, 642, 643, 644, 645, 646,
        647, 648, 650, 651, 652, 653, 654, 655, 656, 657, 658, 659, 660, 661,
        662, 799, 800, 801, 802, 803, 804, 1489, 1490, 1491
    };
    private static final int[][] certSkillsByLevel = {
        {631, 632, 633, 634},
        {631, 632, 633, 634},
        {
            637, 638, 639, 640, 641, 642, 643, 644, 645, 646, 647, 648, 650,
            651, 652, 653, 654, 655, 799, 800, 801, 802, 803, 804, 1489, 1490,
            1491
        },
        {656, 657, 658, 659, 660, 661, 662}
    };

    private static final int[] allCertItemIds = {
        10280, 10281, 10282, 10283, 10284, 10285, 10286, 10287, 10288, 10289, 10290, 10291, 10292, 10293, 10294, 10612
    };
    private static final int[][] certItemsByLevel = {
        {10280},
        {10280},
        {10612, 10281, 10282, 10283, 10284, 10285, 10286, 10287},
        {10288, 10289, 10290, 10291, 10292, 10293, 10294}
    };
    // @formatter:on

    /** Of the certificates, in the order of the arrays above. */
    private static final List<Integer> LEVELS = List.of(65, 70, 75, 80);

    private SubClassSkills() {
        setOnEnterWorld(true);
    }

    @Override
    public void onEnterWorld(Player player) {
        if (!GeneralConfig.SKILL_CHECK_ENABLE) {
            return;
        }

        if (player.isGM() && !GeneralConfig.SKILL_CHECK_GM) {
            return;
        }

        final List<Skill> certSkills = getCertSkills(player);
        if (PlayerClasses.of(player).isSubclassInPlay()) {
            for (Skill s : certSkills) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        player + " has cert skill on subclass :" + s.getName() + "(" + s.getId() + "/" + s.getLevel()
                                + "), class:"
                                + ClassListData.getInstance()
                                        .getClass(player.getPlayerClass())
                                        .className(),
                        IllegalActionPunishmentType.NONE);
                if (GeneralConfig.SKILL_CHECK_REMOVE) {
                    LearnedSkills.forget(player, s.getId());
                }
            }
            return;
        }

        final int[][] cSkills = new int[certSkills.size()][2]; // skillId/skillLevel
        for (int i = certSkills.size(); --i >= 0; ) {
            final Skill skill = certSkills.get(i);
            cSkills[i][0] = skill.getId();
            cSkills[i][1] = skill.getLevel();
        }

        final List<Item> certItems = getCertItems(player);
        final int[][] cItems = new int[certItems.size()][2]; // objectId/number
        for (int i = certItems.size(); --i >= 0; ) {
            final Item item = certItems.get(i);
            cItems[i][0] = item.getObjectId();
            cItems[i][1] = (int) Math.min(item.getCount(), Integer.MAX_VALUE);
        }

        QuestState qs = player.getQuestState("SubClassSkills");
        if (qs == null) {
            qs = newQuestState(player);
        }

        for (Map.Entry<Certificate, CertificateProof> taken :
                Certificates.of(player).entrySet()) {
            final int level = LEVELS.indexOf(taken.getKey().level());
            switch (taken.getValue()) {
                case CertificateProof.Taught(int skillId) -> {
                    final int index = lastIndexOf(cSkills, skillId);
                    if (index < 0) {
                        report(player, taken, "skill not found");
                    } else {
                        cSkills[index][1]--;
                        if (!ArrayUtils.contains(certSkillsByLevel[level], skillId)) {
                            report(player, taken, "skill does not match certificate level");
                        }
                    }
                }
                case CertificateProof.Book(UUID itemId) -> {
                    final int index = lastIndexOf(
                            cItems, IdManager.getInstance().findHandle(itemId).orElse(0));
                    if (index < 0) {
                        report(player, taken, "item not found");
                    } else {
                        cItems[index][1]--;
                        if (!ArrayUtils.contains(
                                certItemsByLevel[level], certItems.get(index).getId())) {
                            report(player, taken, "item found but does not match certificate level");
                        }
                    }
                }
            }
        }

        if ((certSkills != null) && (cSkills != null)) {
            for (int i = cSkills.length; --i >= 0; ) {
                if (cSkills[i][1] == 0) {
                    continue;
                }

                final Skill skill = certSkills.get(i);
                if (cSkills[i][1] > 0) {
                    if (cSkills[i][1] == skill.getLevel()) {
                        PunishmentManager.handleIllegalPlayerAction(
                                player,
                                player + " has invalid cert skill :" + skill.getName() + "(" + skill.getId() + "/"
                                        + skill.getLevel() + ")",
                                IllegalActionPunishmentType.NONE);
                    } else {
                        PunishmentManager.handleIllegalPlayerAction(
                                player,
                                player + " has invalid cert skill :" + skill.getName() + "(" + skill.getId() + "/"
                                        + skill.getLevel() + "), level too high",
                                IllegalActionPunishmentType.NONE);
                    }

                    if (GeneralConfig.SKILL_CHECK_REMOVE) {
                        LearnedSkills.forget(player, skill.getId());
                    }
                } else {
                    PunishmentManager.handleIllegalPlayerAction(
                            player,
                            "Invalid cert skill :" + skill.getName() + "(" + skill.getId() + "/" + skill.getLevel()
                                    + "), level too low",
                            IllegalActionPunishmentType.NONE);
                }
            }
        }

        if ((certItems != null) && (cItems != null)) {
            for (int i = cItems.length; --i >= 0; ) {
                if (cItems[i][1] == 0) {
                    continue;
                }

                final Item item = certItems.get(i);
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Invalid cert item without variable or with wrong count:" + item.getObjectId(),
                        IllegalActionPunishmentType.NONE);
            }
        }
    }

    /** @param counted pairs of an id and how many of it are left */
    private static int lastIndexOf(int[][] counted, int id) {
        for (int index = counted.length; --index >= 0; ) {
            if (counted[index][0] == id) {
                return index;
            }
        }
        return -1;
    }

    private static void report(Player player, Map.Entry<Certificate, CertificateProof> taken, String reason) {
        PunishmentManager.handleIllegalPlayerAction(
                player,
                "Invalid " + taken.getKey() + " with " + taken.getValue() + " - " + reason,
                IllegalActionPunishmentType.NONE);
    }

    private List<Skill> getCertSkills(Player player) {
        final List<Skill> tmp = new ArrayList<>();
        for (Skill s : Skills.from(player, SkillSource.LEARNED).values()) {
            if ((s != null) && (Arrays.binarySearch(allCertSkillIds, s.getId()) >= 0)) {
                tmp.add(s);
            }
        }

        return tmp;
    }

    private List<Item> getCertItems(Player player) {
        final List<Item> tmp = new ArrayList<>();
        for (Item i : player.getInventory().getItems()) {
            if ((i != null) && (Arrays.binarySearch(allCertItemIds, i.getId()) >= 0)) {
                tmp.add(i);
            }
        }

        return tmp;
    }

    public static void main(String[] args) {
        new SubClassSkills();
    }
}
