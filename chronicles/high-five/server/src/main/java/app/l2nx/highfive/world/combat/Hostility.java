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
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.Tower;
import app.l2nx.highfive.entity.actor.instance.Artefact;
import app.l2nx.highfive.entity.actor.instance.Block;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.EffectPoint;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.actor.instance.FortCommander;
import app.l2nx.highfive.entity.actor.instance.FriendlyMob;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.actor.instance.Teleporter;
import app.l2nx.highfive.entity.actor.instance.TerritoryWard;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSides;

/**
 * Who may attack whom. The rules of a method stand in their order of precedence: the first one that applies answers.
 */
public final class Hostility {
    private Hostility() {}

    /** A plain click on the target attacks it; the colour of a target and the relation shown follow the same answer. */
    public static boolean attacksOnClick(Creature attacker, WorldObject target) {
        WorldPartition.assertOwner();
        return switch (target) {
            case Player player -> attacksPlayer(attacker, player, player);
            case Summon summon -> attacksPlayer(attacker, summon.getOwner(), summon);
            case Decoy decoy -> attacksPlayer(attacker, decoy.controller(), decoy);
            case Door door -> attacksDoor(attacker, door);
            case Npc npc -> attacksNpc(attacker, npc);
            default -> false;
        };
    }

    /** An attack on the target is possible at all, forced ones included. */
    public static boolean mayAttack(WorldObject target) {
        WorldPartition.assertOwner();
        return switch (target) {
            case Player _, Summon _ -> true;
            case Artefact _ -> false;
            case SiegeFlag flag -> !flag.isInvul();
            case UCTower _ -> true;
            case Tower tower -> isUnderSiege(tower);
            case Npc npc -> npc.isAttackable() || GameSettings.NPC.get().attackable();
            default -> false;
        };
    }

    /** The NPC attacks the target of its own accord. Range, sight and stealth are the matter of its AI. */
    public static boolean aggressiveTo(Attackable npc, Creature target) {
        WorldPartition.assertOwner();
        return switch (npc) {
            case Guard _ ->
                isKiller(target)
                        || (GameSettings.MONSTER.get().aggression().huntedByGuards() && isAggressiveMonster(target));
            case FriendlyMob _ -> target.isPlayer() && isKiller(target);
            default -> target instanceof Npc other ? fightsAsChaos(npc, other) : isAggressiveToPlayers(npc, target);
        };
    }

    /** Allies of a siege or a territory war: no attack or harmful skill of one reaches the other, forced or not. */
    public static boolean areSiegeAllies(Player player, WorldObject target) {
        WorldPartition.assertOwner();
        final Player other = target.controller();
        if ((other == null) || (other == player) || !isInSiegeZone(player, other)) {
            return false;
        }
        final Siegable siege = SiegeSides.around(player, other);
        return siege == null
                ? SiegeSides.fightForOneTerritory(player, other)
                : (siege instanceof Siege) && SiegeSides.areAllies(siege, player, other);
    }

    /**
     * Area skills and cubics spare the other: a siege ally as above, and in the siege of a fort or a clan hall, whose
     * sides may attack each other by force, everybody of the own side.
     */
    public static boolean areOnOneSiegeSide(Player player, Player other) {
        WorldPartition.assertOwner();
        if (player == other) {
            return true;
        }
        if (!isInSiegeZone(player, other)) {
            return false;
        }
        final Siegable siege = SiegeSides.around(player, other);
        return siege == null
                ? SiegeSides.fightForOneTerritory(player, other)
                : SiegeSides.areAllies(siege, player, other);
    }

    /** Damage takes HP from the target; it holds for hits, reflected damage, areas and damage over time alike. */
    public static boolean takesDamage(WorldObject target) {
        WorldPartition.assertOwner();
        return !(target instanceof Npc npc) || npc.getDisposition().isHarmed();
    }

    /** @param attacked the target itself or what belongs to it: a summon, a decoy */
    private static boolean attacksPlayer(Creature attacker, Player target, Creature attacked) {
        if (target.isInvisible() && target.isGM()) {
            return false;
        }
        // A summon is judged by its master, whoever of the two attacks or is attacked.
        final Player controller = attacker.controller();
        if (attacker.isPlayable() && (controller == target)) {
            return false;
        }
        if (dispositionOf(attacker) == Disposition.FRIENDLY) {
            return false;
        }
        if (attacker.isMonster()) {
            return true;
        }

        if (attacker.isPlayable() && Duels.isFighting(target) && Duels.areInOneDuel(target, controller)) {
            return true;
        }
        // Before the olympiad: team mates of a match cannot attack each other.
        if (attacker.isPlayable() && target.isInParty() && target.getParty().containsPlayer(controller)) {
            return false;
        }
        if (attacker.isPlayable() && OlympiadMatches.isInArena(controller)) {
            return OlympiadMatches.isInArena(target)
                    && OlympiadMatches.hasBegun(target)
                    && (OlympiadMatches.idOf(controller) == OlympiadMatches.idOf(target));
        }
        if (EventPlayers.isOn(target)) {
            return EventPlayers.isSolo(target) || (Teams.of(target) != Teams.of(attacker));
        }
        if (attacker.isPlayable()) {
            // After the olympiad and the event: opponents of a match may belong to one command channel.
            return !target.isInCommandChannelWith(controller)
                    && !isInPeace(target)
                    && !isInPeace(attacked)
                    && !isInPeace(attacker)
                    && !isInPeace(controller)
                    && attacksByClanAndZone(controller, target);
        }
        if ((dispositionOf(attacker) == Disposition.DEFENDER) && (target.getClan() != null)) {
            final Siege siege = SiegeManager.getInstance().getSiege(target);
            return (siege != null) && siege.checkIsAttacker(target.getClan());
        }
        if ((dispositionOf(attacker) == Disposition.GUARD) || (dispositionOf(attacker) == Disposition.ESCORT)) {
            return isOfOtherFaction(attacker, target) || (Karma.of(target) > 0);
        }
        return isFlaggedOrKiller(target);
    }

    private static boolean attacksByClanAndZone(Player controller, Player target) {
        if (areSiegeAllies(controller, target)) {
            return false;
        }
        final Clan clan = target.getClan();
        final Clan attackerClan = controller.getClan();
        if ((clan != null)
                && (attackerClan != null)
                && (target.getWantsPeace() == 0)
                && (controller.getWantsPeace() == 0)
                && !target.isAcademyMember()
                && clan.isAtWarWith(controller.getClanId())
                && attackerClan.isAtWarWith(target.getClanId())) {
            return true;
        }

        final boolean inPvpZone = target.isInsideZone(ZoneId.PVP) && controller.isInsideZone(ZoneId.PVP);
        final boolean inSiegeZone = target.isInsideZone(ZoneId.SIEGE) && controller.isInsideZone(ZoneId.SIEGE);
        // In an arena members of one clan or alliance fight each other, in a siege zone they do not.
        if (inPvpZone && !inSiegeZone) {
            return true;
        }
        if ((clan != null) && clan.isMember(controller.getObjectId())) {
            return false;
        }
        if ((target.getAllyId() != 0) && (target.getAllyId() == controller.getAllyId())) {
            return false;
        }
        if (inPvpZone) {
            return true;
        }
        if (FactionSystemConfig.FACTION_SYSTEM_ENABLED && FactionSides.areOpposed(target, controller)) {
            return true;
        }
        return isFlaggedOrKiller(target);
    }

    private static boolean attacksDoor(Creature attacker, Door door) {
        if (!attacker.isPlayable()) {
            return false;
        }
        if (door.isAttackableDoor()) {
            return true;
        }
        if (!door.isShowHp()) {
            return false;
        }

        final Player controller = attacker.controller();
        if (door.getClanHall() instanceof SiegableHall hall) {
            return hall.isInSiege()
                    && hall.getSiege().doorIsAutoAttackable()
                    && hall.getSiege().checkIsAttacker(controller.getClan());
        }
        if (TerritoryWarManager.getInstance().isTWInProgress()) {
            return !TerritoryWarManager.getInstance().isAllyField(controller, residenceIdOf(door));
        }

        final Clan clan = controller.getClan();
        final boolean isFort = (door.getFort() != null)
                && (door.getFort().getResidenceId() > 0)
                && door.getFort().getZone().isActive();
        if (isFort && (clan != null) && (clan == door.getFort().getOwnerClan())) {
            return false;
        }
        final boolean isCastle = (door.getCastle() != null)
                && (door.getCastle().getResidenceId() > 0)
                && door.getCastle().getZone().isActive();
        if (isCastle && (clan != null) && (clan.getId() == door.getCastle().getOwnerId())) {
            return false;
        }
        return isCastle || isFort;
    }

    private static int residenceIdOf(Door door) {
        if (door.getFort() != null) {
            return door.getFort().getResidenceId();
        }
        return door.getCastle() != null ? door.getCastle().getResidenceId() : 0;
    }

    private static boolean attacksNpc(Creature attacker, Npc target) {
        return switch (target) {
            case UCTower _ -> true;
            case SiegeFlag flag -> !flag.isInvul();
            case Tower tower ->
                (attacker instanceof Player player)
                        && isUnderSiege(tower)
                        && tower.getCastle().getSiege().checkIsAttacker(player.getClan());
            case TerritoryWard ward -> attacksWard(attacker, ward);
            case Trap trap -> !trap.canBeSeen(attacker);
            case Block _ -> !(attacker instanceof Player player) || BlockChecker.isPlaying(player);
            case FestivalMonster _ -> !(attacker instanceof FestivalMonster);
            case TamedBeast beast -> !beast.isFreyaBeast();
            case Monster monster -> attacksMonster(attacker, monster);
            case FortCommander commander -> attacksCommander(attacker, commander);
            case Defender defender -> attacksDefender(attacker, defender);
            default -> attacksByDisposition(attacker, target);
        };
    }

    private static boolean attacksByDisposition(Creature attacker, Npc target) {
        return switch (target.getDisposition()) {
            case DUMMY, MONSTER -> true;
            case ESCORT -> !attacker.isPlayer();
            case GUARD -> (attacker.isMonster() && !attacker.isFakePlayer()) || isOfOtherFaction(target, attacker);
            case FRIENDLY -> (attacker instanceof Player player) && (Karma.of(player) > 0);
            case PEACEFUL -> (target instanceof Teleporter) && attacker.isMonster();
            case DEFENDER, FEATURE -> false;
        };
    }

    private static boolean attacksMonster(Creature attacker, Monster monster) {
        if (monster.isFakePlayer()) {
            return FakePlayersConfig.FAKE_PLAYER_AUTO_ATTACKABLE
                    || monster.isInCombat()
                    || attacker.isMonster()
                    || (monster.getScriptValue() > 0);
        }
        final boolean isGuard =
                (dispositionOf(attacker) == Disposition.GUARD) || (dispositionOf(attacker) == Disposition.ESCORT);
        if (GameSettings.MONSTER.get().aggression().huntedByGuards() && monster.isAggressive() && isGuard) {
            return true;
        }
        // Monsters fight fake players and never each other.
        if (attacker.isMonster()) {
            return attacker.isFakePlayer();
        }
        if (!attacker.isPlayable()
                && !attacker.isAttackable()
                && !(attacker instanceof Trap)
                && !(attacker instanceof EffectPoint)) {
            return false;
        }
        return monster.getDisposition() == Disposition.MONSTER;
    }

    private static boolean attacksDefender(Creature attacker, Defender defender) {
        if (!attacker.isPlayable() || !defender.isResidenceUnderSiege()) {
            return false;
        }
        final Player controller = attacker.controller();
        final int residenceId = defender.getDefendedResidenceId();
        return switch (SiegeSides.of(controller, residenceId)) {
            case DEFENDER -> false;
            case TERRITORY_ATTACKER -> !TerritoryWarManager.getInstance().isAllyField(controller, residenceId);
            case ATTACKER -> true;
            case null -> true;
        };
    }

    private static boolean attacksCommander(Creature attacker, FortCommander commander) {
        return (attacker instanceof Player player)
                && (commander.getFort() != null)
                && (commander.getFort().getResidenceId() > 0)
                && commander.getFort().getSiege().isInProgress()
                && !commander.getFort().getSiege().checkIsDefender(player.getClan());
    }

    private static boolean attacksWard(Creature attacker, TerritoryWard ward) {
        if (ward.isInvul()
                || (ward.getCastle() == null)
                || !ward.getCastle().getZone().isActive()) {
            return false;
        }
        final Player controller = attacker.controller();
        return (controller != null)
                && (TerritoryWarManager.getInstance().getRegisteredTerritoryId(controller) != 0)
                && !TerritoryWarManager.getInstance()
                        .isAllyField(controller, ward.getCastle().getResidenceId());
    }

    private static boolean isInSiegeZone(Player player, Player other) {
        return player.isInsideZone(ZoneId.SIEGE) || other.isInsideZone(ZoneId.SIEGE);
    }

    private static boolean isInPeace(Creature creature) {
        return creature.isInsideZone(ZoneId.PEACE) || creature.isInsideZone(ZoneId.NO_PVP);
    }

    private static boolean isFlaggedOrKiller(Player target) {
        return (Karma.of(target) > 0) || (PvpFlag.of(target) > 0);
    }

    private static boolean isKiller(Creature target) {
        final Player player = target.controller();
        return (player != null) && (Karma.of(player) > 0);
    }

    private static boolean isAggressiveMonster(Creature target) {
        return target.isMonster() && target.asMonster().isAggressive();
    }

    /** NPCs of chaos fight every other NPC around them but those of their own clan. */
    private static boolean fightsAsChaos(Attackable npc, Npc other) {
        return npc.isChaos()
                && other.isAttackable()
                && attacksOnClick(npc, other)
                && npc.isInsideRadius2D(other, npc.getAggroRange())
                && !other.asAttackable().isInMyClan(npc);
    }

    private static boolean isAggressiveToPlayers(Attackable npc, Creature target) {
        final boolean spared = !GameSettings.MONSTER.get().aggression().inPeaceZones() && isInPeace(target);
        final boolean passive = npc.isChampion() && ChampionMonstersConfig.CHAMPION_PASSIVE;
        return npc.isAggressive() && !spared && !passive;
    }

    private static boolean isUnderSiege(Tower tower) {
        return (tower.getCastle() != null)
                && (tower.getCastle().getResidenceId() > 0)
                && tower.getCastle().getSiege().isInProgress();
    }

    /** A guard of one faction against a player of the other. */
    public static boolean isOfOtherFaction(Creature guard, Creature other) {
        if (!FactionSystemConfig.FACTION_SYSTEM_ENABLED
                || !FactionSystemConfig.FACTION_GUARDS_ENABLED
                || !other.isPlayable()) {
            return false;
        }
        final Player player = other.controller();
        return (FactionSides.isGood(player)
                        && guard.asNpc().getTemplate().isClan(FactionSystemConfig.FACTION_EVIL_TEAM_NAME))
                || (FactionSides.isEvil(player)
                        && guard.asNpc().getTemplate().isClan(FactionSystemConfig.FACTION_GOOD_TEAM_NAME));
    }

    private static Disposition dispositionOf(Creature creature) {
        return creature instanceof Npc npc ? npc.getDisposition() : null;
    }
}
