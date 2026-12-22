/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.status.FolkStatus;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.AcquireSkillType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@SingleWriter
public class Folk extends Npc {
    public Folk(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Folk);
        setInvul(false);
    }

    @Override
    public FolkStatus getStatus() {
        WorldPartition.assertOwner();
        return (FolkStatus) super.getStatus();
    }

    @Override
    public void initCharStatus() {
        WorldPartition.assertOwner();
        setStatus(new FolkStatus(this));
    }

    public List<PlayerClass> getClassesToTeach() {
        WorldPartition.assertOwner();
        return getTemplate().getTeachInfo();
    }

    public static void showSkillList(Player player, Npc npc, PlayerClass playerClass) {
        WorldPartition.assertOwner();
        final int npcId = npc.getTemplate().getId();
        if (npcId == 32611) // Tolonis (Officer)
        {
            NpcServices.open(player, NpcService.COLLECT_SKILLS, npc);
            final List<SkillLearn> skills = SkillTreeData.getInstance().getAvailableCollectSkills(player);
            final AcquireSkillList asl = new AcquireSkillList(AcquireSkillType.COLLECT);
            int counts = 0;
            for (SkillLearn s : skills) {
                final Skill sk = SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel());
                if (sk != null) {
                    counts++;
                    asl.addSkill(s.getSkillId(), s.getSkillLevel(), s.getSkillLevel(), 0, 1);
                }
            }

            if (counts == 0) {
                final int minLevel = SkillTreeData.getInstance()
                        .getMinLevelForNewSkill(
                                player, SkillTreeData.getInstance().getCollectSkillTree());
                if (minLevel > 0) {
                    final SystemMessage sm = new SystemMessage(
                            SystemMessageId
                                    .YOU_DO_NOT_HAVE_ANY_FURTHER_SKILLS_TO_LEARN_COME_BACK_WHEN_YOU_HAVE_REACHED_LEVEL_S1);
                    sm.addInt(minLevel);
                    player.sendPacket(sm);
                } else {
                    player.sendPacket(SystemMessageId.THERE_ARE_NO_OTHER_SKILLS_TO_LEARN);
                }
            } else {
                player.sendPacket(asl);
            }
            return;
        }

        if (!npc.getTemplate().canTeach(playerClass)) {
            npc.showNoTeachHtml(player);
            return;
        }

        if (((Folk) npc).getClassesToTeach().isEmpty()) {
            final HtmlDialog html = new HtmlDialog(npc.getObjectId());
            final String sb =
                    "<html><body>I cannot teach you. My class list is empty.<br>Ask admin to fix it. Need add my npcid and classes to skill_learn.sql.<br>NpcId:"
                            + npcId + ", Your playerClass:"
                            + player.getPlayerClass().getId() + "</body></html>";
            html.setHtml(sb);
            DialogWindows.show(player, html);
            return;
        }

        NpcServices.open(player, NpcService.CLASS_SKILLS, npc);
        // Normal skills, No LearnedByFS, no AutoGet skills.
        final Collection<SkillLearn> skills =
                SkillTreeData.getInstance().getAvailableSkills(player, playerClass, false, false);
        final AcquireSkillList asl = new AcquireSkillList(AcquireSkillType.CLASS);
        int count = 0;
        player.setLearningClass(playerClass);
        for (SkillLearn s : skills) {
            if (SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel()) != null) {
                asl.addSkill(
                        s.getSkillId(),
                        s.getSkillLevel(),
                        s.getSkillLevel(),
                        s.getCalculatedLevelUpSp(player.getPlayerClass(), playerClass),
                        0);
                count++;
            }
        }

        if (count == 0) {
            final Map<Integer, SkillLearn> skillTree =
                    SkillTreeData.getInstance().getCompleteClassSkillTree(playerClass);
            final int minLevel = SkillTreeData.getInstance().getMinLevelForNewSkill(player, skillTree);
            if (minLevel > 0) {
                final SystemMessage sm = new SystemMessage(
                        SystemMessageId
                                .YOU_DO_NOT_HAVE_ANY_FURTHER_SKILLS_TO_LEARN_COME_BACK_WHEN_YOU_HAVE_REACHED_LEVEL_S1);
                sm.addInt(minLevel);
                player.sendPacket(sm);
            } else {
                if (player.getPlayerClass().level() == 1) {
                    final SystemMessage sm = new SystemMessage(
                            SystemMessageId
                                    .THERE_ARE_NO_OTHER_SKILLS_TO_LEARN_PLEASE_COME_BACK_AFTER_S1ND_CLASS_CHANGE);
                    sm.addInt(2);
                    player.sendPacket(sm);
                } else {
                    player.sendPacket(SystemMessageId.THERE_ARE_NO_OTHER_SKILLS_TO_LEARN);
                }
            }
        } else {
            player.sendPacket(asl);
        }
    }
}
