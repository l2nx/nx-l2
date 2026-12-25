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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.fishing.FishingChampionshipManager;
import app.l2nx.highfive.fishing.FishingSettings;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillTreeKind;

@SingleWriter
public class Fisherman extends Merchant {
    public Fisherman(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Fisherman);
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

        return "data/html/fisherman/" + pom + ".htm";
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        final FishingSettings.Championship championship =
                GameSettings.FISHING.get().championship();
        if (command.equalsIgnoreCase("FishSkillList")) {
            SkillLearning.getInstance().open(player, SkillTreeKind.FISHING, this);
        } else if (command.startsWith("FishingChampionship")) {
            if (championship.enabled()) {
                FishingChampionshipManager.getInstance().showChampScreen(player, this);
            } else {
                sendHtml(player, this, "no_fish_event001.htm");
            }
        } else if (command.startsWith("FishingReward")) {
            if (championship.enabled()) {
                if (FishingChampionshipManager.getInstance().isWinner(player.getObjectId())) {
                    FishingChampionshipManager.getInstance().getReward(player);
                } else {
                    sendHtml(player, this, "no_fish_event_reward001.htm");
                }
            } else {
                sendHtml(player, this, "no_fish_event001.htm");
            }
        } else {
            super.onBypassFeedback(player, command);
        }
    }

    private void sendHtml(Player player, Npc npc, String htmlName) {
        final HtmlDialog html = new HtmlDialog(npc.getObjectId());
        html.setFile(player, "data/html/fisherman/championship/" + htmlName);
        player.showHtml(html);
    }
}
