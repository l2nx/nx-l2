/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Monsters;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.util.LocationUtil;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class Movements {
    /** Within the reflection, or the open world, the creature is in. */
    public void teleport(Creature creature, Location place) {
        creature.teleToLocation(place, creature.getInstanceId(), 0);
    }

    public void teleport(Creature creature, Location place, int reflection) {
        creature.teleToLocation(place, reflection, 0);
    }

    /** Beside the place, so that players who come together do not stand in one another. */
    public void teleportNear(Player player, Location place) {
        player.teleToLocation(place, true);
    }

    /** @param spread how far from the place at most, along each axis */
    public void teleportNear(Playable playable, Location place, int spread) {
        playable.teleToLocation(place, spread);
    }

    /**
     * Back to where it appears, when it has been led farther away than that. It forgets nobody: that is for whoever asks.
     *
     * @return whether it was fetched
     */
    public boolean fetchHome(Npc npc, int leash) {
        if (npc.calculateDistance2D(npc.getSpawn()) <= leash) {
            return false;
        }
        teleport(npc, npc.getSpawn());
        return true;
    }

    /** On foot, and it forgets whom it fights. */
    public void goHome(Npc npc) {
        Monsters.needed(npc, npc.asAttackable()).returnHome();
    }

    public boolean isAtHome(Npc npc) {
        return npc.staysInSpawnLoc();
    }

    public void turn(Npc npc, int heading) {
        npc.setHeading(heading);
        Replication.emit(npc, PositionCorrected.of(npc));
    }

    /** The town of the region the player is in. */
    public void toTown(Player player) {
        player.teleToLocation(TeleportWhereType.TOWN);
    }

    /** Where it is, whatever it was on its way to. */
    public void halt(Npc npc) {
        npc.stopMove(null);
    }

    public void moveTo(Npc npc, Location place) {
        npc.getAI().setIntentionMoveTo(place);
    }

    public void runTo(Npc npc, Location place) {
        npc.setRunning();
        moveTo(npc, place);
    }

    public void follow(Npc npc, Creature leader) {
        npc.setTarget(leader);
        npc.getAI().setIntentionFollow(leader);
    }

    /** @param route the name of a route of the datapack; hears of its end who asked for {@code routeFinished} */
    public void walkRoute(Npc npc, String route) {
        WalkingManager.getInstance().startMoving(npc, route);
    }

    /** Ends a {@link #follow}. */
    public void stay(Npc npc) {
        npc.setTarget(null);
        npc.getAI().setIntentionIdle();
    }

    /** Runs straight away from the danger, as far as the ground lets it. What it does otherwise is for {@code NpcAi} to say. */
    public void fleeFrom(Npc npc, Location danger, int distance) {
        final double away = Math.toRadians(LocationUtil.calculateAngleFrom(danger, npc));
        final int x = (int) (npc.getX() + (distance * Math.cos(away)));
        final int y = (int) (npc.getY() + (distance * Math.sin(away)));
        runTo(npc, Geo.reachable(npc, x, y, npc.getZ()));
    }

    /** Every player in the zone. In portions: a whole siege may stand there. */
    public void sendAway(BossZone zone, Location place) {
        zone.movePlayersTo(place);
    }

    /**
     * Those who are in the zone now. In portions: a whole raid may stand there. Who comes in later stays, and who has left the game there
     * does not come back to it.
     *
     * @param leaves who of them has to go
     * @param place asked for each of them, so that they may come out apart from one another
     */
    public void sendAway(NoRestartZone zone, Predicate<Player> leaves, Supplier<Location> place) {
        zone.letNobodyBack();
        Parting.sendAwayWithLateOnes(
                zone,
                zone.getPlayersInside(),
                player -> zone.isCharacterInZone(player) && leaves.test(player),
                player -> teleport(player, place.get()));
        // Again after the last of them: who leaves the game before their turn is saved inside.
        MassWork.run(MassWork.Kind.CROWD, zone::letNobodyBack);
    }

    /** It turns, fights and casts, but does not leave its place until {@link #letGo} or its next life. */
    public void immobilize(Npc npc) {
        if (!npc.isImmobilized()) {
            npc.setImmobilized(true);
            Lives.whenOver(npc, () -> letGo(npc));
        }
    }

    public void letGo(Npc npc) {
        npc.setImmobilized(false);
    }

    /** For a scene: until {@link #release} the player, or the summon, neither moves nor fights, wherever they are taken meanwhile. */
    public void hold(Playable playable) {
        playable.abortAttack();
        playable.abortCast();
        Cooldowns.turnSkillsOff(playable);
        playable.setTarget(null);
        playable.stopMove(null);
        playable.setImmobilized(true);
        playable.getAI().setIntentionIdle();
    }

    /** A summon that has followed its owner before goes on doing so. */
    public void release(Playable playable) {
        Cooldowns.turnSkillsOn(playable);
        playable.setImmobilized(false);
        if ((playable instanceof Summon summon) && summon.getFollowStatus()) {
            // Idle, its mind has forgotten that.
            ((SummonAI) summon.getAI()).setStartFollowController(true);
        }
    }

    public void walk(Npc npc) {
        npc.setWalking();
    }

    public void run(Npc npc) {
        npc.setRunning();
    }

    /** How far the NPC gets on a straight way towards the place, from the height it stands at. */
    public Location reachable(Npc npc, int x, int y) {
        return Geo.reachable(npc, x, y, npc.getZ());
    }
}
