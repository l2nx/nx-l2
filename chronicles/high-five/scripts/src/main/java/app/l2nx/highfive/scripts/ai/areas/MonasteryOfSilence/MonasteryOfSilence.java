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
package app.l2nx.highfive.scripts.ai.areas.MonasteryOfSilence;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * @author Kerberos, nonom
 */
@RequiredArgsConstructor
public final class MonasteryOfSilence implements Script {
    private static final int KNIGHT = 18909;
    private static final int CAPTAIN = 18910;
    private static final int SCARECROW = 18912;
    private static final int GUIDE = 22789;
    private static final int SEEKER = 22790;
    private static final int SAVIOR = 22791;
    private static final int ASCETIC = 22793;
    private static final int DIVINITY_JUDGE = 22794;
    private static final int DIVINITY_MANAGER = 22795;

    private static final SkillHolder TRIAL_OF_THE_COUP = new SkillHolder(6303, 1);
    private static final SkillHolder SHOCK = new SkillHolder(6304, 1);
    private static final SkillHolder SACRED_GNOSIS = new SkillHolder(6305, 1);
    private static final SkillHolder SOLINA_STRIKE = new SkillHolder(6306, 1);
    private static final SkillHolder OPUS_OF_THE_WAVE = new SkillHolder(6308, 1);
    private static final SkillHolder LOSS_OF_QUEST = new SkillHolder(6310, 1);
    private static final SkillHolder SOLINA_THRUST = new SkillHolder(6311, 1);
    private static final SkillHolder SOLINA_BLESS = new SkillHolder(6313, 1);

    private static final int ALWAYS = 100;

    private static final int CHANCE_TO_TRAIN = 30;
    private static final int CHANCE_OF_A_LINE = 3;
    private static final int CHANCE_OF_A_THRUST = 10;
    private static final int CHANCE_OF_A_CALL = 20;
    private static final int CHANCE_OF_A_TRIAL = 3;
    private static final int CHANCE_OF_A_GNOSIS = 33;
    private static final int CHANCE_OF_A_SHOCK = 3;
    private static final int CHANCE_OF_A_LOSS = 3;

    private static final double LIFE_AT_WHICH_HE_CALLS = 0.5;
    private static final int TRAINING_GROUND = 400;
    private static final int HATE_OF_A_SCARECROW = 100;
    private static final Duration BETWEEN_TRAININGS = Duration.ofSeconds(30);
    private static final Duration CALM_AFTER_A_LINE = Duration.ofSeconds(10);
    private static final Duration WATCH = Duration.ofSeconds(20);

    private static final NpcStringId[] LINES_OF_A_CAPTAIN = {
        NpcStringId.PUNISH_ALL_THOSE_WHO_TREAD_FOOTSTEPS_IN_THIS_PLACE,
        NpcStringId.WE_ARE_THE_SWORD_OF_TRUTH_THE_SWORD_OF_SOLINA,
        NpcStringId.WE_RAISE_OUR_BLADES_FOR_THE_GLORY_OF_SOLINA
    };
    private static final NpcStringId[] LINES_OF_THE_DIVINITY = {
        NpcStringId.S1_WHY_WOULD_YOU_CHOOSE_THE_PATH_OF_DARKNESS, NpcStringId.S1_HOW_DARE_YOU_DEFY_THE_WILL_OF_EINHASAD
    };

    private final Casting casting;
    private final Death death;
    private final Neighbours neighbours;
    private final NpcAi ai;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Captain> captains = ScriptState.of(Captain.class, Captain::new);
    private final ScriptState<Ascetic> ascetics = ScriptState.of(Ascetic.class, Ascetic::new);

    private static final class Captain {
        private boolean isBusy;

        private TimerScope calm;
    }

    private static final class Ascetic {
        private boolean isWatching;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SCARECROW).spawn(this::standForTraining);
        on.npc(CAPTAIN).attack(this::callAKnight);
        on.npc(KNIGHT).attack(attack -> strikeBack(attack, CHANCE_OF_A_THRUST, SOLINA_THRUST, attack.player()));

        on.npc(GUIDE, SEEKER, SAVIOR, ASCETIC).attacksOnSight(MonasteryOfSilence::isArmed);
        on.npc(GUIDE)
                .attack(attack -> strikeBack(attack, CHANCE_OF_A_TRIAL, TRIAL_OF_THE_COUP, attack.player()))
                .aggroRange(approach -> challenge(approach, CHANCE_OF_A_SHOCK, SHOCK));
        on.npc(SEEKER)
                .attack(attack -> strikeBack(attack, CHANCE_OF_A_GNOSIS, SACRED_GNOSIS, attack.npc()))
                .aggroRange(approach -> challenge(approach, ALWAYS, SOLINA_STRIKE));
        on.npc(SAVIOR).aggroRange(approach -> challenge(approach, ALWAYS, OPUS_OF_THE_WAVE));
        on.npc(ASCETIC)
                .attack(attack -> {
                    if (hatesThePlayerMost(attack)) {
                        watch(attack.npc(), attack.player());
                    }
                })
                .aggroRange(approach -> {
                    if (isArmed(approach.player())) {
                        watch(approach.npc(), approach.player());
                    }
                    challenge(approach, CHANCE_OF_A_LOSS, LOSS_OF_QUEST);
                });

        on.npc(DIVINITY_JUDGE, DIVINITY_MANAGER).skillSeen(this::answerAProvocation);
    }

    private static boolean isArmed(Player player) {
        return player.getActiveWeaponInstance() != null;
    }

    private static boolean happens(int chance) {
        return ClockBridge.random().nextInt(100) < chance;
    }

    private static NpcStringId anyOf(NpcStringId[] lines) {
        return lines[ClockBridge.random().nextInt(lines.length)];
    }

    private void standForTraining(Npc scarecrow) {
        death.prevent(scarecrow);
        ai.pause(scarecrow);
        timers.with(scarecrow).every(BETWEEN_TRAININGS, () -> train(scarecrow));
    }

    private void train(Npc scarecrow) {
        for (Npc soldier : neighbours.of(scarecrow, TRAINING_GROUND, KNIGHT, CAPTAIN)) {
            if (soldier.isInCombat()) {
                continue;
            }
            if (soldier.getId() == CAPTAIN) {
                if (happens(CHANCE_OF_A_LINE)) {
                    cryOut(soldier);
                }
            } else if (happens(CHANCE_TO_TRAIN)) {
                ai.attack(soldier, scarecrow, HATE_OF_A_SCARECROW);
            }
        }
    }

    private void cryOut(Npc captain) {
        speech.say(captain, anyOf(LINES_OF_A_CAPTAIN));
        final Captain state = captains.of(captain);
        state.isBusy = true;
        if (state.calm == null) {
            state.calm = timers.with(captain);
        }
        if (!state.calm.isRunning()) {
            state.calm.after(CALM_AFTER_A_LINE, () -> state.isBusy = false);
        }
    }

    private void callAKnight(Attack attack) {
        final Npc captain = attack.npc();
        final Captain state = captains.of(captain);
        if (state.isBusy
                || captain.isDead()
                || (captain.getCurrentHp() >= (captain.getMaxHp() * LIFE_AT_WHICH_HE_CALLS))
                || !happens(CHANCE_OF_A_CALL)) {
            return;
        }
        state.isBusy = true;
        castIfItCan(captain, captain, SOLINA_BLESS);
        speech.sayInGeneralChat(captain, NpcStringId.FOR_THE_GLORY_OF_SOLINA);
        ai.attack(spawns.spawn(KNIGHT, captain.getLocation()), attack.player());
    }

    private void strikeBack(Attack attack, int chance, SkillHolder skill, Creature target) {
        if (happens(chance) && hatesThePlayerMost(attack)) {
            castIfItCan(attack.npc(), target, skill);
        }
    }

    private boolean hatesThePlayerMost(Attack attack) {
        return ai.enemyOf(attack.npc()) == attack.player();
    }

    private void castIfItCan(Npc npc, Creature target, SkillHolder skill) {
        if (casting.canCast(npc, skill)) {
            casting.cast(npc, target, skill);
        }
    }

    private void challenge(Approach approach, int chance, SkillHolder skill) {
        final Npc solina = approach.npc();
        final Player player = approach.player();
        if (!isArmed(player)) {
            return;
        }
        if (happens(chance)) {
            castIfItCan(solina, player, skill);
        }
        if (!solina.isInCombat()) {
            speech.say(solina, NpcStringId.YOU_CANNOT_CARRY_A_WEAPON_WITHOUT_AUTHORIZATION);
        }
        ai.attack(solina, player);
    }

    /** A missed roll leaves the flag set, so it watches nobody again in this life. */
    private void watch(Npc ascetic, Player player) {
        final Ascetic state = ascetics.of(ascetic);
        if (state.isWatching) {
            return;
        }
        state.isWatching = true;
        timers.with(ascetic, player).after(WATCH, () -> {
            if (happens(CHANCE_OF_A_LOSS)) {
                castIfItCan(ascetic, player, LOSS_OF_QUEST);
                state.isWatching = false;
            }
        });
    }

    private void answerAProvocation(SkillSeen seen) {
        if (seen.skill().hasEffectType(EffectType.AGGRESSION) && seen.targets().contains(seen.npc())) {
            speech.say(seen.npc(), anyOf(LINES_OF_THE_DIVINITY), seen.caster().getName());
            ai.attack(seen.npc(), seen.caster());
        }
    }
}
