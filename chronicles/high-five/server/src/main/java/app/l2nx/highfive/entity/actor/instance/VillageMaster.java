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
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.clan.ClanDissolution;
import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.clan.ClanLeadership;
import app.l2nx.highfive.clan.ClanSubunitManagement;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.subclass.SubclassDialog;
import app.l2nx.highfive.subclass.SubclassTrainer;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * @version $Revision: 1.4.2.3.2.8 $ $Date: 2005/03/29 23:15:15 $
 */
@Slf4j
@SingleWriter
public class VillageMaster extends Folk implements SubclassTrainer {

    public VillageMaster(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.VillageMaster);
    }

    @Override
    public String getHtmlPath(int npcId, int value) {
        WorldPartition.assertOwner();
        String pom = "";
        if (value == 0) {
            pom = Integer.toString(npcId);
        } else {
            pom = npcId + "-" + value;
        }

        return "data/html/villagemaster/" + pom + ".htm";
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        final String[] commandStr = command.split(" ");
        final String actualCommand = commandStr[0];
        String cmdParams = "";
        String cmdParams2 = "";
        if (commandStr.length >= 2) {
            cmdParams = commandStr[1];
        }

        if (commandStr.length >= 3) {
            cmdParams2 = commandStr[2];
        }

        if (actualCommand.equalsIgnoreCase("create_clan")) {
            if (cmdParams.isEmpty()) {
                player.tell(MessageKey.PLEASE_CREATE_YOUR_CLAN_NAME);
                return;
            }

            if (!cmdParams2.isEmpty() || !isValidName(cmdParams)) {
                player.tell(MessageKey.CLAN_NAME_IS_INVALID);
                return;
            }

            ClanFounding.getInstance().found(player, cmdParams, _ -> {});
        } else if (actualCommand.equalsIgnoreCase("create_academy")) {
            if (cmdParams.isEmpty()) {
                return;
            }

            ClanSubunitManagement.found(player, Clan.SUBUNIT_ACADEMY, cmdParams, null);
        } else if (actualCommand.equalsIgnoreCase("rename_pledge")) {
            if (cmdParams.isEmpty() || cmdParams2.isEmpty()) {
                return;
            }

            ClanSubunitManagement.rename(player, Integer.parseInt(cmdParams), cmdParams2);
        } else if (actualCommand.equalsIgnoreCase("create_royal")) {
            if (cmdParams.isEmpty()) {
                return;
            }

            ClanSubunitManagement.found(player, Clan.SUBUNIT_ROYAL1, cmdParams, cmdParams2);
        } else if (actualCommand.equalsIgnoreCase("create_knight")) {
            if (cmdParams.isEmpty()) {
                return;
            }

            ClanSubunitManagement.found(player, Clan.SUBUNIT_KNIGHT1, cmdParams, cmdParams2);
        } else if (actualCommand.equalsIgnoreCase("assign_subpl_leader")) {
            if (cmdParams.isEmpty()) {
                return;
            }

            ClanSubunitManagement.appointCaptain(player, cmdParams, cmdParams2);
        } else if (actualCommand.equalsIgnoreCase("create_ally")) {
            if (cmdParams.isEmpty()) {
                return;
            }

            Alliances.create(player, cmdParams);
        } else if (actualCommand.equalsIgnoreCase("dissolve_ally")) {
            Alliances.dissolve(player);
        } else if (actualCommand.equalsIgnoreCase("dissolve_clan")) {
            ClanDissolution.getInstance().request(player);
        } else if (actualCommand.equalsIgnoreCase("change_clan_leader")) {
            if (cmdParams.isEmpty()) {
                return;
            }

            ClanLeadership.name(player, cmdParams, getObjectId());
        } else if (actualCommand.equalsIgnoreCase("cancel_clan_leader_change")) {
            ClanLeadership.withdraw(player, getObjectId());
        } else if (actualCommand.equalsIgnoreCase("recover_clan")) {
            ClanDissolution.getInstance().takeBack(player);
        } else if (actualCommand.equalsIgnoreCase("increase_clan_level")) {
            if (ClanGrowth.raiseLevel(player)) {
                Replication.emit(player, SkillAnimationPlayed.of(player, 5103, 1));
                Replication.emit(player, CastLaunched.of(player, 5103, 1, List.of(player)));
            }
        } else if (actualCommand.equalsIgnoreCase("learn_clan_skills")) {
            if (player.isClanLeader()) {
                SkillLearning.getInstance().open(player, SkillTreeKind.PLEDGE, this);
            } else {
                final HtmlDialog page = new HtmlDialog();
                page.setFile(player, "data/html/villagemaster/NotClanLeader.htm");
                player.showHtml(page);
            }
            player.tell(ActionCancelled.INSTANCE);
        } else if (command.startsWith("Subclass")) {
            SubclassDialog.answer(this, player, command);
        } else {
            super.onBypassFeedback(player, command);
        }
    }

    @Override
    public String getSubClassMenu(Race race) {
        WorldPartition.assertOwner();
        if (PlayerConfig.ALT_GAME_SUBCLASS_EVERYWHERE || (race != Race.KAMAEL)) {
            return "data/html/villagemaster/SubClass.htm";
        }

        return "data/html/villagemaster/SubClass_NoOther.htm";
    }

    @Override
    public String getSubClassFail() {
        WorldPartition.assertOwner();
        return "data/html/villagemaster/SubClass_Fail.htm";
    }

    @Override
    public boolean checkQuests(Player player) {
        WorldPartition.assertOwner();
        if (player.isNoble()) {
            return true;
        }

        QuestState qs = player.getQuestState("Q00234_FatesWhisper");
        if ((qs == null) || !qs.isCompleted()) {
            return false;
        }

        qs = player.getQuestState("Q00235_MimirsElixir");
        if ((qs == null) || !qs.isCompleted()) {
            return false;
        }

        return true;
    }

    protected boolean checkVillageMasterRace(PlayerClass pClass) {
        return true;
    }

    protected boolean checkVillageMasterTeachType(PlayerClass pClass) {
        return true;
    }

    public boolean checkVillageMaster(int classId) {
        WorldPartition.assertOwner();
        return checkVillageMaster(PlayerClass.getPlayerClass(classId));
    }

    @Override
    public boolean checkVillageMaster(PlayerClass pclass) {
        WorldPartition.assertOwner();
        if (PlayerConfig.ALT_GAME_SUBCLASS_EVERYWHERE) {
            return true;
        }

        return checkVillageMasterRace(pclass) && checkVillageMasterTeachType(pclass);
    }

    private static boolean isValidName(String name) {
        return ServerConfig.CLAN_NAME_TEMPLATE_PATTERN.matcher(name).matches();
    }
}
