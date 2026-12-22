/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.handler;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.html.DialogAction.LearnSkills;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class LearnSkillsHandler implements DialogActionHandler<LearnSkills> {
    @Override
    public Class<LearnSkills> actionType() {
        return LearnSkills.class;
    }

    @Override
    public void follow(Player player, Npc npc, LearnSkills action, String input) {
        if (!(npc instanceof Folk teacher)) {
            return;
        }

        if (!PlayerConfig.ALT_GAME_SKILL_LEARN) {
            Folk.showSkillList(player, teacher, player.getPlayerClass());
        } else if (action.playerClass() != null) {
            Folk.showSkillList(player, teacher, action.playerClass());
        } else {
            showClasses(player, teacher);
        }
    }

    private static void showClasses(Player player, Folk teacher) {
        final List<PlayerClass> classesToTeach = teacher.getClassesToTeach();
        final boolean ownClass = classesToTeach.stream().anyMatch(cid -> cid.equalsOrChildOf(player.getPlayerClass()));

        String text = "<html><body><center>Skill learning:</center><br>";
        if (!ownClass) {
            final String charType = player.getPlayerClass().isMage() ? "fighter" : "mage";
            text +=
                    "Skills of your class are the easiest to learn.<br>Skills of another class of your race are a little harder.<br>Skills for classes of another race are extremely difficult.<br>But the hardest of all to learn are the  "
                            + charType + "skills!<br>";
        }

        if (!classesToTeach.isEmpty()) {
            int count = 0;
            PlayerClass classCheck = player.getPlayerClass();

            while ((count == 0) && (classCheck != null)) {
                for (PlayerClass cid : classesToTeach) {
                    if (cid.level() > classCheck.level()) {
                        continue;
                    }

                    if (SkillTreeData.getInstance()
                            .getAvailableSkills(player, cid, false, false)
                            .isEmpty()) {
                        continue;
                    }

                    text += "<a action=\"bypass -h npc_" + teacher.getObjectId() + "_SkillList " + cid.getId()
                            + "\">Learn " + cid + "'s class Skills</a><br>\n";
                    count++;
                }

                classCheck = classCheck.getParent();
            }
        } else {
            text += "No Skills.<br>";
        }

        text += "</body></html>";

        DialogWindows.show(player, new HtmlDialog(teacher.getObjectId(), text));
    }
}
