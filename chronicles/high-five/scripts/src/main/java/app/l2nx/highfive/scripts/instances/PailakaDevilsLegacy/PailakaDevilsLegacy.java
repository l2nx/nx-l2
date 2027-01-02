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
package app.l2nx.highfive.scripts.instances.PailakaDevilsLegacy;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.scripts.quests.Q00129_PailakaDevilsLegacy.Q00129_PailakaDevilsLegacy;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import org.apache.commons.lang3.ArrayUtils;

/**
 * The Devil's Isle: one player fights through its pirates to Lematan. At half of his health he flees to his ship, where his followers
 * strengthen him, and the player has to end the fight there.
 *
 * @author St3eT
 */
public final class PailakaDevilsLegacy implements Script {
    private static final int TEMPLATE_ID = 44;
    private static final int SURVIVOR = 32498;
    private static final int LEMATAN = 18633;
    private static final int FOLLOWER = 18634;
    private static final int POWDER_KEG = 18622;
    private static final int TREASURE_CHEST = 32495;
    private static final int[] TIGRESSES = {14916, 14917};
    private static final int WATER = 20109;
    private static final int ISLE = 200000;

    private static final Location ENTRANCE = new Location(76427, -219045, -3780);
    private static final Location SHORE = new Location(86116, -209117, -3774);
    private static final Location SHIP = new Location(85000, -208699, -3336);

    /** Of the quest that leads here. */
    private static final int ENTER_PAILAKA = 1;

    private static final int FIND_A_GUIDE = 2;

    private static final SkillHolder WATER_CANNON = new SkillHolder(5708, 1);
    private static final SkillHolder WHIRLPOOL = new SkillHolder(5709, 1);
    private static final SkillHolder TRIPLE_SWORD = new SkillHolder(5710, 1);
    private static final SkillHolder POWER_OF_RAGE = new SkillHolder(5711, 1);
    private static final SkillHolder ENERGY_DITCH = new SkillHolder(5712, 1);
    private static final SkillHolder BOOM_UP = new SkillHolder(5714, 1);
    private static final SkillHolder CALL_OF_THE_FOLLOWERS = new SkillHolder(5756, 1);
    private static final int LOOK_OF_A_TELEPORT = 4671;

    private static final int CHANCE_OF_THE_WATER_CANNON = 30;
    private static final int CHANCE_OF_RAGE = 10;
    private static final int CHANCE_OF_A_BLOW_ON_THE_SHIP = 50;
    private static final int LENGTH_OF_THE_SHIP = 800;

    private static final Duration UNTIL_THE_FIRST_WATER_CANNON = Duration.ofSeconds(1);
    private static final Duration BETWEEN_TWO_WATER_CANNONS = Duration.ofSeconds(5);
    private static final Duration UNTIL_HE_IS_SENT_AGAIN = Duration.ofSeconds(5);
    private static final Duration LENGTH_OF_THE_TELEPORT = Duration.ofSeconds(2);
    private static final Duration UNTIL_THE_FIRST_ROUND = Duration.ofMillis(10);
    private static final Duration UNTIL_THE_FIRST_HELP = Duration.ofSeconds(4);
    private static final Duration A_ROUND = Duration.ofSeconds(15);

    private static final int AROUND_A_KEG = 600;
    private static final double LEAST_HARM_OF_A_KEG = 500;
    private static final int MORE_HARM_OF_A_KEG = 200;
    private static final Duration UNTIL_A_KEG_IS_GONE = Duration.ofSeconds(2);
    private static final Duration UNTIL_A_CHEST_IS_GONE = Duration.ofSeconds(3);
    private static final Duration IN_THE_WATER = Duration.ofSeconds(1);

    /** Each row is as likely as the others. */
    private static final List<Treasure> TREASURES = List.of(
            Treasure.builder().itemId(13048).most(10).build(),
            Treasure.builder().itemId(13048).most(10).build(),
            Treasure.builder().itemId(13049).most(5).build(),
            Treasure.builder().itemId(13150).most(2).build(),
            Treasure.builder().itemId(13059).most(7).build(),
            Treasure.builder().itemId(13032).most(10).build(),
            Treasure.builder().itemId(13033).most(10).build());

    private final Quests quests;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Drops drops;
    private final Neighbours neighbours;
    private final ReflectionScope<Object> isle;
    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);
    private final ScriptState<Vessel> vessels = ScriptState.of(Vessel.class, Vessel::new);
    private final ScriptState<Swimmer> swimmers = ScriptState.of(Swimmer.class, Swimmer::new);

    @Builder(toBuilder = true)
    private record Treasure(int itemId, int most) {}

    private enum Stage {
        ON_THE_GROUND,
        ON_HIS_WAY,
        ON_THE_SHIP
    }

    private static final class Fight {
        private Stage stage = Stage.ON_THE_GROUND;
        /** What he does at this stage. */
        private TimerScope deeds;
    }

    /** A keg or a chest. */
    private static final class Vessel {
        private boolean broken;
    }

    private static final class Swimmer {
        private TimerScope wayBack;
    }

    PailakaDevilsLegacy(
            Reflections reflections,
            Quests quests,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Casting casting,
            Death death,
            Drops drops,
            Neighbours neighbours) {
        isle = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.quests = quests;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.casting = casting;
        this.death = death;
        this.drops = drops;
        this.neighbours = neighbours;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SURVIVOR).link("enter", this::enter);
        isle.npc(on, LEMATAN)
                .attack(blow -> answer(blow.npc()))
                .moveFinished(this::boardTheShip)
                .died(lematan -> deedsOf(lematan).cancelAll())
                .kill(kill -> end(kill.npc()));
        isle.npc(on, POWDER_KEG).attack(this::explode);
        isle.npc(on, TREASURE_CHEST).attack(this::open);
        on.zone(WATER).enter(this::awaitTheWayBack);
        on.zone(ISLE).exit(this::dismissTheTigress);
    }

    private void enter(Click click) {
        final Player player = click.player();
        final QuestProgress quest = quests.of(player, Q00129_PailakaDevilsLegacy.class);
        if (!quest.isStarted()) {
            return;
        }

        final EntryOutcome outcome = isle.enterTogether(player, List.of(player), ENTRANCE, _ -> true);
        if (outcome == EntryOutcome.REFUSED) {
            return;
        }
        if (outcome == EntryOutcome.NEW) {
            isle.spawnGroupInTurn(player.getInstanceId(), "isle", _ -> {});
        }

        if (quest.isAtStep(ENTER_PAILAKA)) {
            quest.advanceTo(FIND_A_GUIDE);
            click.open("32498-01.htm");
        } else {
            click.open("32498-02.htm");
        }
    }

    private TimerScope deedsOf(Npc lematan) {
        final Fight fight = fights.of(lematan);
        if (fight.deeds == null) {
            fight.deeds = timers.with(lematan);
        }
        return fight.deeds;
    }

    private void answer(Npc lematan) {
        final Fight fight = fights.of(lematan);
        if (lematan.isDead() || (fight.stage != Stage.ON_THE_GROUND)) {
            return;
        }

        final TimerScope deeds = deedsOf(lematan);
        if (!deeds.isRunning()) {
            deeds.every(UNTIL_THE_FIRST_WATER_CANNON, BETWEEN_TWO_WATER_CANNONS, () -> castTheWaterCannon(lematan));
        }
        if (lematan.getCurrentHp() < (lematan.getMaxHp() * 0.5)) {
            fight.stage = Stage.ON_HIS_WAY;
            deeds.cancelAll();
            ai.pause(lematan);
            movements.runTo(lematan, SHORE);
            deeds.every(UNTIL_HE_IS_SENT_AGAIN, () -> movements.runTo(lematan, SHORE));
        }
    }

    private void castTheWaterCannon(Npc lematan) {
        final Creature enemy = ai.enemyOf(lematan);
        if ((enemy != null) && isDrawn(CHANCE_OF_THE_WATER_CANNON)) {
            casting.cast(lematan, enemy, WATER_CANNON);
        }
    }

    private static boolean isDrawn(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }

    private void boardTheShip(Npc lematan) {
        final Fight fight = fights.of(lematan);
        if (fight.stage != Stage.ON_HIS_WAY) {
            return;
        }

        fight.stage = Stage.ON_THE_SHIP;
        fight.deeds.cancelAll();
        Replication.emit(lematan, SkillAnimationPlayed.of(lematan, LOOK_OF_A_TELEPORT, 1, (int)
                LENGTH_OF_THE_TELEPORT.toMillis()));
        fight.deeds.after(LENGTH_OF_THE_TELEPORT, () -> beginOnTheShip(lematan, fight.deeds));
    }

    private void beginOnTheShip(Npc lematan, TimerScope deeds) {
        ai.forgetHate(lematan);
        ai.resume(lematan);
        movements.teleport(lematan, SHIP);
        spawns.moveSpawnPoint(lematan, SHIP);
        casting.cast(lematan, lematan, CALL_OF_THE_FOLLOWERS);
        isle.spawnGroup(lematan, "followers").forEach(follower -> {
            ai.pause(follower);
            movements.immobilize(follower);
        });
        deeds.every(UNTIL_THE_FIRST_HELP, A_ROUND, () -> strengthen(lematan));
        deeds.every(UNTIL_THE_FIRST_ROUND, A_ROUND, () -> fightOnTheShip(lematan));
    }

    private void strengthen(Npc lematan) {
        isle.findAll(lematan, FOLLOWER).stream()
                .filter(follower -> !follower.isDead())
                .forEach(follower -> casting.cast(follower, lematan, ENERGY_DITCH));
    }

    private void fightOnTheShip(Npc lematan) {
        final Creature enemy = ai.enemyOf(lematan);
        if ((enemy != null) && (lematan.calculateDistance3D(enemy) > LENGTH_OF_THE_SHIP)) {
            movements.teleport(lematan, SHIP);
        }
        if (isDrawn(CHANCE_OF_RAGE)) {
            casting.cast(lematan, lematan, POWER_OF_RAGE);
        }
        if ((enemy != null) && isDrawn(CHANCE_OF_A_BLOW_ON_THE_SHIP)) {
            casting.cast(lematan, enemy, ClockBridge.random().nextInt(2) == 0 ? WHIRLPOOL : TRIPLE_SWORD);
        }
    }

    private void end(Npc lematan) {
        isle.findAll(lematan, FOLLOWER).forEach(spawns::despawn);
        isle.spawnGroup(lematan, "adventurer");
    }

    private void explode(Attack blow) {
        final Npc keg = blow.npc();
        if ((blow.damage() <= 0) || vessels.of(keg).broken) {
            return;
        }

        vessels.of(keg).broken = true;
        neighbours.forEach(keg, AROUND_A_KEG, Monster.class, monster -> burn(monster, keg));
        casting.cast(keg, BOOM_UP);
        timers.with(keg).after(UNTIL_A_KEG_IS_GONE, () -> spawns.despawn(keg));
    }

    private void burn(Monster monster, Npc keg) {
        if (!monster.isDead()) {
            ai.attack(monster, keg);
            death.wound(monster, LEAST_HARM_OF_A_KEG + ClockBridge.random().nextInt(MORE_HARM_OF_A_KEG + 1), keg);
        }
    }

    private void open(Attack blow) {
        final Npc chest = blow.npc();
        if (vessels.of(chest).broken) {
            return;
        }

        vessels.of(chest).broken = true;
        final Treasure treasure = TREASURES.get(ClockBridge.random().nextInt(TREASURES.size()));
        drops.drop(
                chest,
                blow.player(),
                treasure.itemId(),
                1L + ClockBridge.random().nextInt(treasure.most()));
        timers.with(chest).after(UNTIL_A_CHEST_IS_GONE, () -> spawns.despawn(chest));
    }

    private void awaitTheWayBack(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player)
                || player.isDead()
                || player.isTeleporting()
                || !isle.isInside(player)) {
            return;
        }
        final Swimmer swimmer = swimmers.of(player);
        if ((swimmer.wayBack == null) || !swimmer.wayBack.isRunning()) {
            swimmer.wayBack = timers.with(player);
            swimmer.wayBack.after(IN_THE_WATER, () -> bringBack(player));
        }
    }

    /** Who has left the run within the second stays where they are. */
    private void bringBack(Player player) {
        if (isle.isInside(player)) {
            movements.teleport(player, ENTRANCE);
        }
    }

    /** It belongs to the sword, which is of use only here. */
    private void dismissTheTigress(ZoneVisit visit) {
        if (visit.creature() instanceof Player player) {
            final Summon summon = player.getSummon();
            if ((summon != null) && ArrayUtils.contains(TIGRESSES, summon.getId())) {
                spawns.dismiss(summon);
            }
        }
    }
}
