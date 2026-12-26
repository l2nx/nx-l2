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
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;

/**
 * The entrance of the Crystal Caverns; each way behind it is a script of its own.<br>
 * Original sources: theone, L2JEmu, L2JOfficial, L2JFree Contributing authors: TGS, Lantoc, Janiii, Gigiikun, RosT
 */
public final class CrystalCaverns implements Script {
    static final int TEMPLATE_ID = 10;

    private static final int GUIDE = 32281;
    private static final int CONTAMINATED_CRYSTAL = 9690;
    private static final int DOOR_OF_THE_HALLS = 24220021;

    private static final int LEAST_LEVEL = 78;
    private static final int NEAR_THE_LEADER = 1_000;

    private static final Location ENTRANCE = new Location(143348, 148707, -11972);
    private static final Location PLACE_OF_THE_GUIDE = new Location(143172, 148894, -11975);

    private static final String CHOICE_OF_THE_WAY = "32281.htm";
    private static final String OUTSIDE = "32281-outside.htm";

    private final Caverns caverns;
    private final Parties parties;
    private final Items items;
    private final Spawns spawns;
    private final ReflectionScope<Object> dungeon;

    CrystalCaverns(Reflections reflections, Caverns caverns, Parties parties, Items items, Spawns spawns) {
        dungeon = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.caverns = caverns;
        this.parties = parties;
        this.items = items;
        this.spawns = spawns;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.requirePage(CHOICE_OF_THE_WAY);
        on.requirePage(OUTSIDE);
        on.npc(GUIDE).firstTalk(this::greet).talk(this::enter);
        dungeon.npc(on, GUIDE).link("EmeraldSteam", this::openTheHalls);
    }

    private void greet(Talk talk) {
        talk.open(dungeon.isInside(talk.npc()) ? CHOICE_OF_THE_WAY : OUTSIDE);
    }

    private void enter(Talk talk) {
        final Player player = talk.player();
        final List<Player> party = parties.partyOf(player);
        final EntryOutcome outcome = dungeon.enterTogether(
                player,
                party,
                ENTRANCE,
                caverns::leadsAParty,
                EntryRule.fromLevel(LEAST_LEVEL),
                EntryRule.meeting(
                        member -> items.has(member, CONTAMINATED_CRYSTAL),
                        MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED),
                EntryRule.near(NEAR_THE_LEADER));
        if (outcome == EntryOutcome.NEW) {
            party.forEach(member -> member.tell(ScriptText.WELCOME_TO_CRYSTAL_CAVERNS));
            spawns.spawn(GUIDE, PLACE_OF_THE_GUIDE, player.getInstanceId());
        }
    }

    private void openTheHalls(Click click) {
        final Npc guide = click.npc();
        // Another player may have chosen a way while the page was open.
        if (!guide.isSpawned()) {
            return;
        }

        dungeon.spawnGroup(guide, "beforeTheGates");
        dungeon.openDoor(guide, DOOR_OF_THE_HALLS);
        spawns.despawn(guide);
    }
}
