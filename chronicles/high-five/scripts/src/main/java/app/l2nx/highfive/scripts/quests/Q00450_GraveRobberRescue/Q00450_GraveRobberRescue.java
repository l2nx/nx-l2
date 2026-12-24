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
package app.l2nx.highfive.scripts.quests.Q00450_GraveRobberRescue;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Grave Robber Rescue (450)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00450_GraveRobberRescue implements Script {
    // NPCs
    private static final int KANEMIKA = 32650;
    private static final int WARRIOR = 32651;

    // Monster
    private static final int WARRIOR_MON = 22741;

    // Item
    private static final int EVIDENCE_OF_MIGRATION = 14876;

    // Misc
    private static final int MIN_LEVEL = 80;
    private static final int EVIDENCES = 10;
    private static final int CHANCE_TO_SAVE = 66;
    private static final Duration ATTACK = Duration.ofMinutes(10);
    // Hate that no blow of somebody else outweighs soon.
    private static final int DETERMINED = 999;

    private static final int SAVE_THE_WARRIORS = 1;
    private static final int RETURN = 2;

    private final ScriptState<Escape> escapes = ScriptState.of(Escape.class, Escape::new);

    /** A saved warrior runs away and gives nothing more. */
    private static final class Escape {
        private boolean begun;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 450).items(EVIDENCE_OF_MIGRATION);

        quest.start(KANEMIKA)
                .daily("32650-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32650-02.htm")
                .offer("32650-01.htm")
                .pages("32650-04.htm", "32650-05.htm", "32650-06.html")
                .accept("32650-07.htm");
        quest.talk(KANEMIKA)
                .atStep(SAVE_THE_WARRIORS)
                .run(talk ->
                        talk.open(items.has(talk.player(), EVIDENCE_OF_MIGRATION) ? "32650-09.html" : "32650-08.html"));
        quest.talk(KANEMIKA).atStep(RETURN).run(this::reward);
        quest.talk(WARRIOR).atStep(SAVE_THE_WARRIORS).run(this::wake);
    }

    private void wake(QuestTalk talk) {
        if (escapes.of(talk.npc()).begun) {
            return;
        }

        if (ClockBridge.random().nextInt(100) < CHANCE_TO_SAVE) {
            save(talk);
        } else {
            turnIntoAMonster(talk);
        }
    }

    private void save(QuestTalk talk) {
        final Npc warrior = talk.npc();
        escapes.of(warrior).begun = true;
        movements.moveTo(warrior, new Location(warrior.getX() + 100, warrior.getY() + 100, warrior.getZ()));
        timers.with(warrior).after(Duration.ofSeconds(3), () -> spawns.despawn(warrior));

        items.giveQuestItem(talk.player(), EVIDENCE_OF_MIGRATION, 1);
        if (items.count(talk.player(), EVIDENCE_OF_MIGRATION) >= EVIDENCES) {
            talk.progress().advanceTo(RETURN);
        }
        talk.open("32651-01.html");
    }

    private void turnIntoAMonster(QuestTalk talk) {
        final Npc warrior = talk.npc();
        speech.say(
                warrior,
                ClockBridge.random().nextBoolean() ? NpcStringId.GRUNT_OH : NpcStringId.GRUNT_WHAT_S_WRONG_WITH_ME);
        spawns.despawn(warrior);

        final Npc monster = spawns.spawnNear(WARRIOR_MON, warrior.getLocation());
        timers.with(monster).after(ATTACK, () -> spawns.despawn(monster));
        ai.attack(monster, talk.player(), DETERMINED);
        talk.player()
                .tell(ScreenLineShown.of(
                                NpcStringId
                                        .THE_GRAVE_ROBBER_WARRIOR_HAS_BEEN_FILLED_WITH_DARK_ENERGY_AND_IS_ATTACKING_YOU,
                                Duration.ofSeconds(5))
                        .at(Position.MIDDLE_CENTER));
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 65000); // Glory days reward: 6 886 980 exp, 8 116 410 sp, 371 400 Adena
        talk.progress().finish();
        talk.open("32650-10.html");
    }
}
