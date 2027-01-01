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
package app.l2nx.highfive.scripts.ai.areas.DragonValley;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/** @author St3eT */
@RequiredArgsConstructor
public final class DragonValley implements Script {
    private static final int NECROMANCER = 22858;
    private static final int EXPLODING_ORC_GHOST = 22818;
    private static final int WRATHFUL_ORC_GHOST = 22819;
    private static final int DRAKOS_WARRIOR = 22822;
    private static final int DRAKOS_ASSASSIN = 22823;
    private static final int DRAKOS_GUARDIAN = 22824;
    private static final int SCORPION_BONES = 22826;
    private static final int PARASITIC_LEECH = 22828;
    private static final int DRAKOS_HUNTER = 22862;
    private static final int[] REACT_TO_SPOIL = {
        DRAKOS_WARRIOR,
        DRAKOS_ASSASSIN,
        DRAKOS_GUARDIAN,
        22825, // Giant Scorpion Bones
        SCORPION_BONES,
        22827, // Batwing Drake
        PARASITIC_LEECH,
        22829, // Emerald Drake
        22830, // Gem Dragon
        22831, // Dragon Tracker of the Valley
        22832, // Dragon Scout of the Valley
        22833, // Sand Drake Tracker
        22834, // Dust Dragon Tracker
        22860, // Hungry Parasitic Leech
        22861, // Hard Scorpion Bones
        DRAKOS_HUNTER
    };

    private static final int GREATER_HERB_OF_MANA = 8604;
    private static final int SUPERIOR_HERB_OF_MANA = 8605;
    private static final SkillHolder SELF_DESTRUCTION = new SkillHolder(6850, 1);
    private static final int MORALE_BOOST = 6885;

    private static final int MOST_GHOSTS = 2;
    private static final int GHOST_CHANCE_OF_A_BLOW = 1;
    private static final int GHOST_CHANCE_OF_THE_DEATH = 20;
    private static final int REACH_OF_THE_EXPLOSION = 250;
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(3);
    private static final int ASSASSIN_CHANCE = 5;
    private static final int LEAST_ASSASSINS = 3;
    private static final int MOST_ASSASSINS = 5;
    private static final int LEAST_MEMBERS = 3;
    private static final int LEAST_LEVEL = 80;
    private static final int REACH_OF_THE_BOOST = 1500;
    private static final int TENTHS_OF_A_LEVEL = 10;
    private static final int HIGHEST_BOOST = 3;

    private final Casting casting;
    private final Death death;
    private final Drops drops;
    private final NpcAi ai;
    private final Parties parties;
    private final Scenes scenes;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Necromancer> necromancers = ScriptState.of(Necromancer.class, Necromancer::new);
    private final ScriptState<Drakos> drakos = ScriptState.of(Drakos.class, Drakos::new);

    private static final class Necromancer {
        private int ghosts;
    }

    private static final class Drakos {
        private boolean hasCalled;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(NECROMANCER)
                .spawn(this::tellOfTheKillAtOnce)
                .attack(this::callGhosts)
                .kill(kill -> callGhosts(kill.npc(), kill.attacker(), GHOST_CHANCE_OF_THE_DEATH));
        on.npc(EXPLODING_ORC_GHOST).spawn(this::tellOfTheKillAtOnce).castFinished(this::burst);
        on.npc(DRAKOS_WARRIOR, DRAKOS_GUARDIAN, DRAKOS_HUNTER).attack(this::callAssassins);
        on.npc(DRAKOS_ASSASSIN, SCORPION_BONES, PARASITIC_LEECH).spawn(scenes::showAsSummoned);
        on.npc(REACT_TO_SPOIL).spawn(this::tellOfTheKillAtOnce).kill(this::rewardTheSpoil);
    }

    private void tellOfTheKillAtOnce(Npc npc) {
        death.tellOfTheKillAfter(npc, Duration.ZERO);
    }

    private void callGhosts(Attack attack) {
        if (!attack.npc().isDead()) {
            callGhosts(attack.npc(), attack.attacker(), GHOST_CHANCE_OF_A_BLOW);
        }
    }

    private void callGhosts(Npc necromancer, Playable enemy, int chance) {
        final Necromancer state = necromancers.of(necromancer);
        final RandomGenerator random = ClockBridge.random();
        if ((state.ghosts >= MOST_GHOSTS) || (random.nextInt(100) >= chance)) {
            return;
        }

        final Location place = above(necromancer);
        final Npc exploding = spawns.spawn(EXPLODING_ORC_GHOST, place, 0, false, true);
        ai.attack(exploding, enemy);
        explodeNear(exploding, enemy.getObjectId());
        state.ghosts++;
        if ((state.ghosts < MOST_GHOSTS) && random.nextBoolean()) {
            ai.attack(spawns.spawn(WRATHFUL_ORC_GHOST, place), enemy);
            state.ghosts++;
        }
    }

    private static Location above(Npc npc) {
        return new Location(npc.getX(), npc.getY(), npc.getZ() + 20, npc.getHeading());
    }

    /** It fights on until a blast begins, and again after one that came to nothing: nobody was in reach, or it was broken off. */
    private void explodeNear(Npc ghost, int enemyHandle) {
        final TimerScope looks = timers.with(ghost);
        looks.every(BETWEEN_TWO_LOOKS, () -> {
            final WorldObject enemy = World.findObject(enemyHandle);
            // A teleporting player is no object of the world until the client has loaded the place.
            final boolean enemyIsGone = (enemy == null) && (World.getPlayer(enemyHandle) == null);
            if (ghost.isDead() || enemyIsGone) {
                looks.cancelAll();
                ai.resume(ghost);
                return;
            }
            if (casting.isCasting(ghost, SELF_DESTRUCTION)) {
                return;
            }

            if (ghost.isCoreAIDisabled()) {
                // No blast with this look: out of its reach, the ghost has to come nearer first.
                ai.resume(ghost);
            } else if ((enemy != null)
                    && (ghost.calculateDistance3D(enemy) < REACH_OF_THE_EXPLOSION)
                    && casting.cast(ghost, SELF_DESTRUCTION)) {
                ai.pause(ghost);
            }
        });
    }

    private void burst(Cast cast) {
        if (cast.skill().getId() == SELF_DESTRUCTION.getSkillId()) {
            death.kill(cast.npc(), cast.target());
        }
    }

    private void callAssassins(Attack attack) {
        final Npc caller = attack.npc();
        final Drakos state = drakos.of(caller);
        final RandomGenerator random = ClockBridge.random();
        if (state.hasCalled
                || caller.isDead()
                || (caller.getCurrentHp() >= (caller.getMaxHp() / 2))
                || (random.nextInt(100) >= ASSASSIN_CHANCE)) {
            return;
        }

        state.hasCalled = true;
        final int assassins = random.nextInt(LEAST_ASSASSINS, MOST_ASSASSINS + 1);
        for (int assassin = 0; assassin < assassins; assassin++) {
            ai.attack(spawns.summonNear(DRAKOS_ASSASSIN, above(caller)), attack.attacker());
        }
    }

    private void rewardTheSpoil(Kill kill) {
        if ((kill.npc() instanceof Attackable monster) && monster.isSpoiled()) {
            final int herb = ClockBridge.random().nextBoolean() ? GREATER_HERB_OF_MANA : SUPERIOR_HERB_OF_MANA;
            drops.drop(monster, kill.player(), herb, 1);
            boost(parties.partyOf(kill.player()), monster);
        }
    }

    private void boost(List<Player> party, Npc monster) {
        if (party.size() < LEAST_MEMBERS) {
            return;
        }

        final List<Player> near = party.stream()
                .filter(member -> monster.calculateDistance3D(member) < REACH_OF_THE_BOOST)
                .toList();
        final int tenths = near.stream()
                .filter(member -> member.getLevel() >= LEAST_LEVEL)
                .mapToInt(member -> tenthsOf(member.getPlayerClass()))
                .sum();
        final int level = Math.min(tenths / TENTHS_OF_A_LEVEL, HIGHEST_BOOST);
        if (level > 0) {
            casting.strikeEach(near, new SkillHolder(MORALE_BOOST, level));
        }
    }

    private static int tenthsOf(PlayerClass playerClass) {
        return switch (playerClass) {
            case ARCANA_LORD -> 15;
            case ELEMENTAL_MASTER, SPECTRAL_MASTER -> 14;
            case FORTUNE_SEEKER -> 9;
            case EVA_TEMPLAR, SHILLIEN_TEMPLAR -> 8;
            case DREADNOUGHT, MAESTRO -> 7;
            case HELL_KNIGHT, PHOENIX_KNIGHT -> 6;
            case TRICKSTER -> 5;
            case MALE_SOUL_HOUND, FEMALE_SOUL_HOUND, SPECTRAL_DANCER, SWORD_MUSE -> 4;
            case ARCHMAGE, MYSTIC_MUSE, SOULTAKER, STORM_SCREAMER, TITAN -> 3;
            case ADVENTURER,
                    DOMINATOR,
                    DOOMBRINGER,
                    DUELIST,
                    GHOST_HUNTER,
                    GHOST_SENTINEL,
                    GRAND_KHAVATARI,
                    MOONLIGHT_SENTINEL,
                    SAGITTARIUS,
                    WIND_RIDER -> 2;
            case DOOMCRYER, JUDICATOR -> 1;
            case CARDINAL, EVA_SAINT, SHILLIEN_SAINT -> -6;
            default -> 0;
        };
    }
}
