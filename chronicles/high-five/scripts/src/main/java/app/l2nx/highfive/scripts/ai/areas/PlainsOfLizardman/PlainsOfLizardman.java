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
package app.l2nx.highfive.scripts.ai.areas.PlainsOfLizardman;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * The plants and frogs of the Plains of the Lizardmen help whoever strikes them, and a killed Tanta Lizardman may leave a blessing.
 *
 * @author Gnacik, malyelfik
 */
@RequiredArgsConstructor
public final class PlainsOfLizardman implements Script {
    private static final int SPIRIT = 18919;
    private static final int TANTA_GUARD = 18862;
    private static final int FANTASY_MUSHROOM = 18864;
    private static final int TANTA_SCOUT = 22768;
    private static final int TANTA_MAGICIAN = 22773;
    private static final int TANTA_SUMMONER = 22774;
    private static final int[] TANTA_LIZARDMEN = {
        TANTA_SCOUT, 22769, 22770, 22771, 22772, TANTA_MAGICIAN, TANTA_SUMMONER
    };

    private static final SkillHolder STUN = new SkillHolder(6622, 1);
    private static final SkillHolder DEMOTIVATION_HEX = new SkillHolder(6425, 1);
    private static final SkillHolder EXPLOSION = new SkillHolder(6427, 1);
    /** Of a sticky mushroom, a rainbow frog and an energy plant. */
    private static final Map<Integer, SkillHolder> LAST_GIFTS =
            Map.of(18865, new SkillHolder(6428, 1), 18866, new SkillHolder(6430, 1), 18868, new SkillHolder(6430, 1));

    private static final SkillHolder[] ENERGIES_OF_LIFE = {
        new SkillHolder(6625, 1), new SkillHolder(6626, 2), new SkillHolder(6627, 3)
    };
    private static final SkillHolder[] ENERGIES_OF_MANA = {
        new SkillHolder(6628, 1), new SkillHolder(6629, 2), new SkillHolder(6630, 3)
    };
    private static final SkillHolder POWER = new SkillHolder(6631, 1);
    private static final SkillHolder ATTACK_SPEED = new SkillHolder(6633, 1);
    private static final SkillHolder CRITICAL_RATE = new SkillHolder(6635, 1);
    private static final SkillHolder MOVING_SPEED = new SkillHolder(6636, 1);
    private static final SkillHolder AURA_OF_MYSTERY = new SkillHolder(6638, 1);
    private static final SkillHolder BANE_OF_AURAS = new SkillHolder(6639, 1);
    private static final SkillHolder ENERGIZING_AURA = new SkillHolder(6640, 1);
    private static final SkillHolder RANGE = new SkillHolder(6674, 1);
    private static final SkillHolder[] AURAS = {MOVING_SPEED, AURA_OF_MYSTERY, ENERGIZING_AURA};
    private static final SkillHolder[] ANY = {POWER, ATTACK_SPEED, CRITICAL_RATE, BANE_OF_AURAS, RANGE};

    private static final int GUARD_CHANCE_OF_1000 = 1;
    private static final double LIFE_AT_WHICH_IT_SUMMONS = 0.6;
    private static final int SMELL = 1_000;
    private static final int REACH_OF_THE_EXPLOSION = 200;
    private static final Duration UNTIL_THE_EXPLOSION = Duration.ofSeconds(4);
    private static final Duration SPIRIT_STAYS = Duration.ofSeconds(6);

    private final Casting casting;
    private final Death death;
    private final Movements movements;
    private final Neighbours neighbours;
    private final NpcAi ai;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Struck> struck = ScriptState.of(Struck.class, Struck::new);

    private static final class Struck {
        private boolean hasAnswered;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TANTA_SUMMONER).attack(this::summon);
        on.npc(FANTASY_MUSHROOM).attack(this::lure);
        LAST_GIFTS.forEach((npcId, gift) -> on.npc(npcId).attack(attack -> {
            death.kill(attack.npc(), attack.player());
            casting.cast(spirit(attack.npc()), attack.player(), gift);
        }));
        on.npc(TANTA_LIZARDMEN).kill(this::leaveBlessings);
    }

    private void summon(Attack attack) {
        final Npc summoner = attack.npc();
        final Struck state = struck.of(summoner);
        if (state.hasAnswered
                || summoner.isDead()
                || (summoner.getCurrentHp() >= (summoner.getMaxHp() * LIFE_AT_WHICH_IT_SUMMONS))) {
            return;
        }
        state.hasAnswered = true;
        casting.cast(summoner, DEMOTIVATION_HEX);
        for (int scout = 0; scout < 2; scout++) {
            ai.attack(spawns.spawn(TANTA_SCOUT, placeOf(summoner)), attack.player());
        }
    }

    private static Location placeOf(Npc npc) {
        return new Location(npc.getX(), npc.getY(), npc.getZ());
    }

    /** Its smell brings lizardmen, and then it bursts among them. */
    private void lure(Attack attack) {
        final Npc mushroom = attack.npc();
        final Struck state = struck.of(mushroom);
        if (state.hasAnswered) {
            return;
        }
        state.hasAnswered = true;
        death.prevent(mushroom);
        neighbours
                .of(mushroom, SMELL, TANTA_MAGICIAN, TANTA_SCOUT)
                .forEach(lizardman -> movements.runTo(lizardman, placeOf(mushroom)));
        final int playerHandle = attack.player().getObjectId();
        timers.with(mushroom).after(UNTIL_THE_EXPLOSION, () -> burst(mushroom, World.getPlayer(playerHandle)));
    }

    /** @param player {@code null} when they have left the game */
    private void burst(Npc mushroom, Player player) {
        casting.cast(mushroom, EXPLOSION);
        neighbours.forEach(mushroom, REACH_OF_THE_EXPLOSION, Attackable.class, monster -> {
            if (monster.isDead()) {
                return;
            }
            casting.cast(mushroom, monster, STUN);
            if (player != null) {
                ai.attack(monster, player);
            }
        });
        death.kill(mushroom, player);
    }

    private void leaveBlessings(Kill kill) {
        final RandomGenerator random = ClockBridge.random();
        final Npc lizardman = kill.npc();
        final Player killer = kill.player();
        if (random.nextInt(1000) < GUARD_CHANCE_OF_1000) {
            ai.attack(spawns.spawn(TANTA_GUARD, lizardman.getLocation(), lizardman.getInstanceId()), killer);
        }

        // One roll for all of them: the rarer the blessing, the more of the others come with it.
        final int roll = random.nextInt(100);
        final Npc spirit = spirit(lizardman);
        if (roll <= 42) {
            casting.cast(spirit, killer, oneOf(ENERGIES_OF_LIFE, 7, 45));
        }
        if (roll <= 11) {
            casting.cast(spirit, killer, oneOf(ENERGIES_OF_MANA, 8, 60));
            casting.cast(spirit, killer, oneOf(AURAS, 3, 6));
        }
        if (roll <= 25) {
            casting.cast(spirit, killer, ANY[random.nextInt(ANY.length)]);
        }
        if (roll <= 10) {
            casting.cast(spirit, killer, RANGE);
        }
        if (roll <= 1) {
            final int best = random.nextInt(100);
            if (best <= 34) {
                casting.cast(spirit, killer, POWER);
                casting.cast(spirit, killer, ATTACK_SPEED);
                casting.cast(spirit, killer, CRITICAL_RATE);
            } else if (best < 67) {
                casting.cast(spirit, killer, RANGE);
            } else {
                casting.cast(spirit, killer, ENERGIES_OF_LIFE[2]);
                casting.cast(spirit, killer, ENERGIES_OF_MANA[2]);
            }
        }
    }

    /** @param mostForTheBest of 100, as {@code mostForTheSecond} is; the first one is left for the rest */
    private static SkillHolder oneOf(SkillHolder[] blessings, int mostForTheBest, int mostForTheSecond) {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll <= mostForTheBest) {
            return blessings[2];
        }
        return roll <= mostForTheSecond ? blessings[1] : blessings[0];
    }

    /** Nobody sees it; it casts what a dead one cannot. */
    private Npc spirit(Npc of) {
        final Npc spirit = spawns.spawn(SPIRIT, of.getLocation(), of.getInstanceId());
        timers.with(spirit).after(SPIRIT_STAYS, () -> spawns.despawn(spirit));
        return spirit;
    }
}
