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
package app.l2nx.highfive.scripts.quests.warden;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The four who are kept in the Rim Pailaka: they bless and fight, and none of them outlives another. */
@Component
@RequiredArgsConstructor
public class Investigators {
    private static final int KNIGHT = 36562;
    private static final int RANGER = 36563;
    private static final int MAGE = 36564;
    private static final int WARRIOR = 36565;
    private static final int[] ALL = {KNIGHT, RANGER, MAGE, WARRIOR};

    private static final Map<Integer, SkillHolder> BLESSINGS = Map.of(
            KNIGHT, new SkillHolder(5970, 1),
            RANGER, new SkillHolder(5971, 1),
            MAGE, new SkillHolder(5972, 1),
            WARRIOR, new SkillHolder(5973, 1));

    /** What the warrior says is not known. */
    private static final Map<Integer, NpcStringId> LAST_WORDS = Map.of(
            KNIGHT, NpcStringId.I_CAN_T_STAND_IT_ANYMORE_AAH,
            RANGER, NpcStringId.KYAAAK,
            MAGE, NpcStringId.GASP_HOW_CAN_THIS_BE);

    private static final Duration BLESSES = Duration.ofMinutes(2);
    private static final int BLESSING_RANGE = 75;
    /** Wide enough for the bodies of both, which the range of the blessing does not count. */
    private static final int BLESSING_VIEW = 150;

    private static final Duration BEGINS_TO_LOOK_AROUND = Duration.ofMinutes(2);
    private static final Duration LOOKS_AROUND = Duration.ofSeconds(5);
    private static final Duration OTHERS_FOLLOW = Duration.ofMillis(1_500);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    private static final double WOUNDED = 0.4;
    private static final double DYING = 0.1;

    private final Timers timers;
    private final Spawns spawns;
    private final Speech speech;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Neighbours neighbours;

    private final ScriptState<Duty> duties = ScriptState.of(Duty.class, Duty::new);

    private static final class Duty {
        /** {@code null} until the investigator is there. */
        private TimerScope work;
    }

    /** For what a script adds to them, as a talk. */
    public static int[] ids() {
        return ALL.clone();
    }

    /** @param lost told with the one who has died, when the others are about to follow and the dungeon to close */
    public void register(ScriptRegistration on, WardenDungeons<?> dungeons, Consumer<Npc> lost) {
        dungeons.npc(on, ALL)
                .spawn(this::begin)
                .attack(attack -> complain(attack.npc()))
                .kill(kill -> fall(kill.npc(), dungeons.around(kill.npc()), lost));
    }

    /**
     * @param places of the knight, the ranger, the mage and the warrior
     * @return them in this order
     */
    public List<Npc> bring(List<Location> places, int reflection) {
        return IntStream.range(0, ALL.length)
                .mapToObj(number -> spawns.spawn(ALL[number], places.get(number), reflection))
                .toList();
    }

    private void begin(Npc investigator) {
        final TimerScope work = timers.with(investigator);
        duties.of(investigator).work = work;
        work.every(BLESSES, () -> bless(investigator));
        work.every(BEGINS_TO_LOOK_AROUND, LOOKS_AROUND, () -> lookForEnemies(investigator));
        if (investigator.getId() == KNIGHT) {
            speech.say(investigator, NpcStringId.WARRIORS_HAVE_YOU_COME_TO_HELP_THOSE_WHO_ARE_IMPRISONED_HERE);
        }
    }

    private void bless(Npc investigator) {
        if (investigator.isDead()) {
            return;
        }
        neighbours.forEach(investigator, BLESSING_VIEW, Player.class, player -> {
            if (LocationUtil.checkIfInRange(BLESSING_RANGE, investigator, player, false)) {
                casting.cast(investigator, player, BLESSINGS.get(investigator.getId()));
            }
        });
    }

    private void lookForEnemies(Npc investigator) {
        if (investigator.isDead() || (ai.intentionOf(investigator) == Intention.ATTACK)) {
            return;
        }
        neighbours.forEach(investigator, investigator.getAggroRange(), Monster.class, monster -> {
            if (!monster.isDead()) {
                ai.attack(investigator, monster);
            }
        });
    }

    private void complain(Npc investigator) {
        final double health = investigator.getCurrentHp() / investigator.getMaxHp();
        if (health <= DYING) {
            speech.say(investigator, NpcStringId.UGH_IT_HURTS_DOWN_TO_THE_BONES);
        } else if (health <= WOUNDED) {
            speech.say(investigator, NpcStringId.YOUR_MIND_IS_GOING_BLANK);
        }
    }

    private void fall(Npc fallen, ReflectionScope<?> dungeon, Consumer<Npc> lost) {
        final NpcStringId lastWords = LAST_WORDS.get(fallen.getId());
        if (lastWords != null) {
            speech.say(fallen, lastWords);
        }
        dungeon.timers(fallen).after(OTHERS_FOLLOW, () -> {
            rest(fallen, dungeon);
            death.killEach(
                    allIn(fallen, dungeon).filter(other -> !other.isDead()).toList());
            dungeon.endIn(fallen, TIME_TO_LEAVE);
            lost.accept(fallen);
        });
    }

    /** They bless and look for enemies no more. */
    private void rest(Npc inside, ReflectionScope<?> dungeon) {
        allIn(inside, dungeon).map(duties::of).filter(duty -> duty.work != null).forEach(duty -> duty.work.cancelAll());
    }

    private static Stream<Npc> allIn(Npc inside, ReflectionScope<?> dungeon) {
        return Arrays.stream(ALL).mapToObj(id -> dungeon.find(inside, id)).filter(Objects::nonNull);
    }

    /** The dungeon is won: the knight thanks everybody, and all of them rest. */
    public void thank(Npc inside, ReflectionScope<?> dungeon) {
        rest(inside, dungeon);
        final Npc knight = dungeon.find(inside, KNIGHT);
        if (knight != null) {
            speech.sayInShoutChat(
                    knight,
                    NpcStringId
                            .YOU_VE_DONE_IT_WE_BELIEVED_IN_YOU_WARRIOR_WE_WANT_TO_SHOW_OUR_SINCERITY_THOUGH_IT_IS_SMALL_PLEASE_GIVE_ME_SOME_OF_YOUR_TIME);
        }
    }
}
