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
package app.l2nx.highfive.scripts.quests.Q00316_DestroyPlagueCarriers;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import lombok.RequiredArgsConstructor;

/**
 * Destroy Plague Carriers (316)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00316_DestroyPlagueCarriers implements Script {
    // NPC
    private static final int ELLENIA = 30155;

    // Items
    private static final int WERERAT_FANG = 1042;
    private static final int VAROOL_FOULCLAW_FANG = 1043;

    // Monsters
    private static final int SUKAR_WERERAT = 20040;
    private static final int SUKAR_WERERAT_LEADER = 20047;
    private static final int VAROOL_FOULCLAW = 27020;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int NO_LIMIT = 0;
    private static final int PRICE_OF_A_WERERAT_FANG = 30;
    private static final int PRICE_OF_THE_FOULCLAW_FANG = 10000;
    private static final int MANY_FANGS = 10;
    private static final int BONUS_FOR_MANY = 5000;

    private static final int DESTROY_THE_RATMEN = 1;

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    private final ScriptState<Voice> voices = ScriptState.of(Voice.class, Voice::new);

    /** He cries out at the first blow only. */
    private static final class Voice {
        private boolean used;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 316).items(WERERAT_FANG, VAROOL_FOULCLAW_FANG);

        quest.start(ELLENIA)
                .requires(player -> player.getRace() == Race.ELF, "30155-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30155-02.htm")
                .offer("30155-03.htm")
                .accept("30155-04.htm");
        quest.talk(ELLENIA).atStep(DESTROY_THE_RATMEN).run(this::reward);
        quest.link(ELLENIA, "30155-09.html").atStep(DESTROY_THE_RATMEN).open();
        quest.link(ELLENIA, "30155-08.html").atStep(DESTROY_THE_RATMEN).run(click -> {
            click.progress().finishRepeatable();
            click.open("30155-08.html");
        });

        quest.kill(SUKAR_WERERAT, SUKAR_WERERAT_LEADER)
                .atStep(DESTROY_THE_RATMEN)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), WERERAT_FANG, 1, NO_LIMIT));
        quest.kill(VAROOL_FOULCLAW)
                .atStep(DESTROY_THE_RATMEN)
                .byRandomMember(player -> !items.has(player, VAROOL_FOULCLAW_FANG))
                .run(kill -> items.collect(kill.player(), kill.npc(), VAROOL_FOULCLAW_FANG, 1, 1));
        on.npc(VAROOL_FOULCLAW).attack(hit -> cryOut(hit.npc()));
    }

    private void cryOut(Npc varool) {
        final Voice voice = voices.of(varool);
        if (!voice.used) {
            voice.used = true;
            speech.say(varool, NpcStringId.WHY_DO_YOU_OPPRESS_US_SO);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        final long wererats = items.count(player, WERERAT_FANG);
        final long foulclaws = items.count(player, VAROOL_FOULCLAW_FANG);
        final long fangs = wererats + foulclaws;
        if (fangs == 0) {
            talk.open("30155-05.html");
            return;
        }

        items.rewardAdena(
                player,
                (wererats * PRICE_OF_A_WERERAT_FANG)
                        + (foulclaws * PRICE_OF_THE_FOULCLAW_FANG)
                        + (fangs >= MANY_FANGS ? BONUS_FOR_MANY : 0));
        items.takeAll(player, WERERAT_FANG, VAROOL_FOULCLAW_FANG);
        talk.open("30155-07.html");
    }
}
