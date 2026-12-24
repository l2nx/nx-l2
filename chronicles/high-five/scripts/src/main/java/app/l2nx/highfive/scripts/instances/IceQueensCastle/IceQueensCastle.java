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
package app.l2nx.highfive.scripts.instances.IceQueensCastle;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra.Q10285_MeetingSirra;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;

/**
 * The castle of the Ice Queen before the great battle: the player sees how Freya puts an end to the fight, a step of the quest Meeting Sirra.
 *
 * @author Adry_85
 */
public final class IceQueensCastle implements Script {
    private static final int JINIA = 32781;
    private static final int FREYA = 18847;
    private static final int[] SOLDIERS = {18848, 18849, 18926};
    private static final int ARCHERY_KNIGHT = 22767;

    private static final int TEMPLATE_ID = 137;
    private static final int DOOR = 23140101;
    private static final int LEAST_LEVEL = 82;
    private static final Location START = new Location(114000, -112357, -11200, 0, 0);
    private static final Location EXIT = new Location(113883, -108777, -848, 0, 0);

    private static final Location STAND_OF_FREYA = new Location(114730, -114805, -11200, 50, 0);
    private static final Duration FREYA_COMES = Duration.ofMinutes(1);
    private static final Duration FREYA_CASTS = Duration.ofMinutes(3);
    private static final Duration LENGTH_OF_THE_MOVIE = Duration.ofSeconds(24);
    private static final SkillHolder ETERNAL_BLIZZARD = new SkillHolder(6276, 1);

    /** All that a soldier can have in view. */
    private static final int VIEW = 4_000;

    private static final int UNSHAKABLE_HATE = 999_999;

    // Q10285 itself still asks for this number instead of the step.
    private static final QuestCounter MEMO_STATE = QuestCounter.named("memoState");
    private static final int MEMO_GOES_TO_THE_CASTLE = 2;
    private static final int MEMO_HAS_SEEN_FREYA = 3;
    private static final int HAS_SEEN_FREYA = 10;

    private final Quests quests;
    private final Timers timers;
    private final Spawns spawns;
    private final Speech speech;
    private final Movements movements;
    private final Casting casting;
    private final NpcAi ai;
    private final Neighbours neighbours;
    private final Scenes scenes;

    private final ScriptState<Soldier> soldiers = ScriptState.of(Soldier.class, Soldier::new);
    private final ReflectionScope<Run> castle;

    /** Nothing is remembered of a run but by its NPCs. */
    private static final class Run {}

    private static final class Soldier {
        private boolean fights;
    }

    IceQueensCastle(
            Reflections reflections,
            Quests quests,
            Timers timers,
            Spawns spawns,
            Speech speech,
            Movements movements,
            Casting casting,
            NpcAi ai,
            Neighbours neighbours,
            Scenes scenes) {
        castle = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.quests = quests;
        this.timers = timers;
        this.spawns = spawns;
        this.speech = speech;
        this.movements = movements;
        this.casting = casting;
        this.ai = ai;
        this.neighbours = neighbours;
        this.scenes = scenes;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(JINIA).talk(this::enter);
        castle.npc(on, FREYA).spawn(this::begin).castFinished(this::endWithTheBlizzard);
        castle.npc(on, SOLDIERS).sees(this::blessAndFight);
    }

    private void enter(Talk talk) {
        if (talk.player().getLevel() < LEAST_LEVEL) {
            talk.player().tell(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        } else {
            castle.enter(talk.player(), START);
        }
    }

    private void begin(Npc freya) {
        castle.openDoor(freya, DOOR);
        timers.with(freya).after(FREYA_COMES, () -> movements.moveTo(freya, STAND_OF_FREYA));
        timers.with(freya).after(FREYA_CASTS, () -> {
            speech.say(freya, NpcStringId.I_CAN_NO_LONGER_STAND_BY);
            movements.stay(freya);
            casting.cast(freya, ETERNAL_BLIZZARD);
        });
    }

    private void blessAndFight(Sight sight) {
        final Npc soldier = sight.npc();
        if (!(sight.seen() instanceof Player player) || soldiers.of(soldier).fights) {
            return;
        }
        if (attackTheKnights(soldier)) {
            soldiers.of(soldier).fights = true;
            timers.with(soldier).every(Duration.ofSeconds(5), Duration.ofSeconds(3), () -> attackTheKnights(soldier));
        }
        speech.say(soldier, NpcStringId.S1_MAY_THE_PROTECTION_OF_THE_GODS_BE_UPON_YOU, player.getName());
    }

    /** @return whether there is one */
    private boolean attackTheKnights(Npc soldier) {
        final List<Npc> knights = neighbours.of(soldier, VIEW, ARCHERY_KNIGHT);
        knights.forEach(knight -> ai.attack(soldier, knight, UNSHAKABLE_HATE));
        return !knights.isEmpty();
    }

    private void endWithTheBlizzard(Cast cast) {
        if (cast.skill() == ETERNAL_BLIZZARD.getSkill()) {
            timers.with(cast.npc()).after(Duration.ofSeconds(1), () -> showTheDefeat(cast.npc()));
        }
    }

    private void showTheDefeat(Npc freya) {
        final List<Player> members = castle.members(freya).stream()
                .filter(member -> member.getInstanceId() == freya.getInstanceId())
                .toList();
        members.forEach(member -> {
            advanceTheQuest(member);
            castle.release(member);
        });
        final List<Player> witnesses = members.stream()
                .filter(member -> member.getInstanceId() == freya.getInstanceId())
                .toList();
        scenes.forPlayers(witnesses).movie(Movie.SC_BOSS_FREYA_FORCED_DEFEAT);
        for (Player witness : witnesses) {
            timers.with(witness).after(LENGTH_OF_THE_MOVIE, () -> castle.leave(witness, EXIT));
        }
        spawns.despawn(freya);
    }

    /** Also of who has left the castle before the end, and before the movie: whoever leaves during it has seen her defeat too. */
    private void advanceTheQuest(Player member) {
        final QuestProgress sirra = quests.of(member, Q10285_MeetingSirra.class);
        if (sirra.isStarted() && (sirra.get(MEMO_STATE) == MEMO_GOES_TO_THE_CASTLE)) {
            sirra.set(MEMO_STATE, MEMO_HAS_SEEN_FREYA);
            sirra.advanceTo(HAS_SEEN_FREYA);
        }
    }
}
