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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.EkimusMouth;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.annotations.RegisterEvent;
import app.l2nx.highfive.mechanics.events.annotations.RegisterType;
import app.l2nx.highfive.mechanics.events.holders.OnSeedOfInfinityStage;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import java.util.ArrayList;
import java.util.List;

public class EkimusMouth extends Script {
    // NPC
    private static final int EKIMUS_MOUTH = 32537;
    private static final int CLOSED_MOUTH = 32538;

    private static final Location[] MOUTHS = {
        new Location(-182996, 206510, -12896, 40959),
        new Location(-183002, 205944, -12896, 24576),
        new Location(-183589, 206510, -12896, 57343),
        new Location(-183586, 205947, -12896, 8192)
    };

    private final Mouths mouths = new Mouths();

    /** The four that stand at the seed. */
    static final class Mouths {
        private final List<Npc> all = new ArrayList<>();

        /** The halls are fought for in the first stage and defended in the fourth. */
        void show(int stage) {
            all.forEach(Npc::deleteMe);
            all.clear();
            final int npcId = (stage == 1) || (stage == 4) ? EKIMUS_MOUTH : CLOSED_MOUTH;
            for (Location place : MOUTHS) {
                all.add(addSpawn(npcId, place));
            }
        }
    }

    public EkimusMouth() {
        addStartNpc(EKIMUS_MOUTH);
        addFirstTalkId(EKIMUS_MOUTH);
        addTalkId(EKIMUS_MOUTH);
    }

    @Override
    public void onActivate() {
        mouths.show(SeedOfInfinityManager.getCurrentStage());
    }

    @RegisterEvent(EventType.ON_SEED_OF_INFINITY_STAGE)
    @RegisterType(ListenerRegisterType.GLOBAL)
    public void onStage(OnSeedOfInfinityStage event) {
        mouths.show(event.stage());
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = event;
        QuestState qs = player.getQuestState(getName());
        if (qs == null) {
            qs = newQuestState(player);
        }

        if (event.equalsIgnoreCase("hos_enter")) {
            if (SeedOfInfinityManager.getCurrentStage() == 1) {
                htmltext = "32537-1.htm";
            } else if (SeedOfInfinityManager.getCurrentStage() == 4) {
                htmltext = "32537-2.htm";
            }
        } else if (event.equalsIgnoreCase("hoe_enter")) {
            if (SeedOfInfinityManager.getCurrentStage() == 1) {
                htmltext = "32537-3.htm";
            } else if (SeedOfInfinityManager.getCurrentStage() == 4) {
                htmltext = "32537-4.htm";
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        QuestState qs = player.getQuestState(getName());
        if (qs == null) {
            qs = newQuestState(player);
        }

        return "32537.htm";
    }
}
