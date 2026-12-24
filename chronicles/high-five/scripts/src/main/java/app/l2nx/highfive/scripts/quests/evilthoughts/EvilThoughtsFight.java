/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.evilthoughts;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Shilen's Evil Thoughts attack a player who talks with an NPC, one player at a time at each NPC. */
@Component
@RequiredArgsConstructor
public class EvilThoughtsFight {
    private static final Duration LONGEST_FIGHT = Duration.ofMinutes(5);
    private static final SkillHolder NPC_HEAL = new SkillHolder(4065, 8);
    private static final int REACH_OF_THE_HELPER = 600;
    private static final int LEAST_MILLIS_TO_HEAL = 10_001;
    private static final int MOST_MILLIS_TO_HEAL = 30_000;

    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<CalledNpc> monsters = ScriptState.of(CalledNpc.class, CalledNpc::new);
    private final ScriptState<Target> targets = ScriptState.of(Target.class, Target::new);

    /** Whom the monster came for. */
    private static final class Target {
        private int playerId;
    }

    public boolean isOnAt(Npc helper) {
        return monsters.of(helper).isThere();
    }

    /** The monster leaves with its player, or when the time is over. */
    public void begin(QuestClick click, EvilThoughts thoughts) {
        final Npc helper = click.npc();
        final Player player = click.player();
        speech.say(helper, NpcStringId.S1_THAT_STRANGER_MUST_BE_DEFEATED_HERE_IS_THE_ULTIMATE_HELP, player.getName());

        final Npc monster = spawns.spawn(thoughts.npcId(), thoughts.place(), helper.getInstanceId());
        final int playerId = player.getObjectId();
        monsters.of(helper).set(monster, player);
        targets.of(monster).playerId = playerId;
        speech.say(monster, NpcStringId.YOU_ARE_NOT_THE_OWNER_OF_THAT_ITEM);
        ai.attack(monster, player);

        final TimerScope untilItLeaves = timers.with(monster);
        untilItLeaves.after(LONGEST_FIGHT, () -> giveUp(monster));
        untilItLeaves.every(Duration.ofSeconds(1), () -> {
            // Who has come back is another object.
            if (World.getPlayer(playerId) != player) {
                spawns.despawn(monster);
            }
        });
        if (thoughts.helperHeals()) {
            healLater(helper, monster, player);
        }
    }

    /** Only who it came for gets the sculpture, whoever of their party has killed it. */
    public void whenWon(QuestRegistration quest, EvilThoughts thoughts, Consumer<QuestKill> handler) {
        quest.kill(thoughts.npcId()).atStep(thoughts.step()).byEveryMember().run(kill -> {
            if (targets.of(kill.npc()).playerId == kill.player().getObjectId()) {
                items.give(kill.player(), thoughts.sculpture(), 1);
                handler.accept(kill);
            }
        });
    }

    public void sayGoodbye(QuestKill kill) {
        speech.say(
                kill.npc(),
                NpcStringId.S1_YOU_MAY_HAVE_WON_THIS_TIME_BUT_NEXT_TIME_I_WILL_SURELY_CAPTURE_YOU,
                kill.player().getName());
    }

    private void giveUp(Npc monster) {
        if (!monster.isDead()) {
            speech.say(monster, NpcStringId.NEXT_TIME_YOU_WILL_NOT_ESCAPE);
            spawns.despawn(monster);
        }
    }

    private void healLater(Npc helper, Npc monster, Player player) {
        final int delay = ClockBridge.random().nextInt(LEAST_MILLIS_TO_HEAL, MOST_MILLIS_TO_HEAL + 1);
        timers.with(monster).after(Duration.ofMillis(delay), () -> {
            if (!monster.isDead()) {
                heal(helper, player);
                healLater(helper, monster, player);
            }
        });
    }

    private void heal(Npc helper, Player player) {
        if (!helper.isInsideRadius3D(player, REACH_OF_THE_HELPER)) {
            speech.say(helper, NpcStringId.LOOK_HERE_S1_DON_T_FALL_TOO_FAR_BEHIND, player.getName());
        } else if (!player.isDead()) {
            casting.cast(helper, player, NPC_HEAL);
        }
    }
}
