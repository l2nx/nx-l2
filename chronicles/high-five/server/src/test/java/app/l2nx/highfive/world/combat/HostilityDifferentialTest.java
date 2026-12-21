/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Tower;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.holders.player.Duel;
import app.l2nx.highfive.entity.actor.instance.Artefact;
import app.l2nx.highfive.entity.actor.instance.Block;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.instance.ControlTower;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.instance.EffectPoint;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.FortCommander;
import app.l2nx.highfive.entity.actor.instance.FriendlyMob;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.actor.instance.Teleporter;
import app.l2nx.highfive.entity.actor.instance.TerritoryWard;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.residences.AbstractResidence;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The old overridden rules against {@link Hostility}, over every combination of attacker and state of the target. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HostilityDifferentialTest {
    private static final int ATTACKER_ID = 1;
    private static final int TARGET_ID = 2;

    private final Set<ZoneId> attackerZones = EnumSet.noneOf(ZoneId.class);
    private final Set<ZoneId> targetZones = EnumSet.noneOf(ZoneId.class);
    private final Clan attackerClan = clan();
    private final Clan targetClan = clan();
    private final Siege siege = mock(Siege.class, withSettings().stubOnly());
    private final Castle castle = mock(Castle.class, withSettings().stubOnly());
    private final Player attacker = player(ATTACKER_ID, attackerZones);
    private final Player target = player(TARGET_ID, targetZones);
    private Siege siegeHere;

    private static <T> T real(Class<T> type) {
        return mock(type, withSettings().stubOnly().defaultAnswer(CALLS_REAL_METHODS));
    }

    private static Clan clan() {
        return mock(Clan.class, withSettings().stubOnly());
    }

    private static Player player(int id, Set<ZoneId> zones) {
        final Player player = real(Player.class);
        setField(player, "objectId", id);
        doAnswer(call -> zones.contains(call.<ZoneId>getArgument(0)))
                .when(player)
                .isInsideZone(any());
        return player;
    }

    private <T extends Creature> T npc(Class<T> type, Disposition disposition) {
        final T npc = real(type);
        final NpcTemplate template = mock(NpcTemplate.class, withSettings().stubOnly());
        when(template.isClan(FactionSystemConfig.FACTION_EVIL_TEAM_NAME)).thenReturn(true);
        doReturn(template).when(npc).getTemplate();
        doReturn(false).when(npc).isFakePlayer();
        setField(npc, "objectId", 3);
        setField(npc, Creature.class, "team", Team.NONE, Team.class);
        setField(npc, "disposition", disposition);
        return npc;
    }

    private Map<String, Creature> attackers() {
        final Map<String, Creature> attackers = new LinkedHashMap<>();
        attackers.put("player", attacker);
        final Servitor servitor = real(Servitor.class);
        setField(servitor, "owner", attacker);
        setField(servitor, "objectId", 4);
        attackers.put("servitor", servitor);
        final Decoy decoy = real(Decoy.class);
        setField(decoy, "owner", attacker);
        setField(decoy, "team", Team.NONE);
        attackers.put("decoy", decoy);
        final Trap trap = npc(Trap.class, Disposition.FEATURE);
        setField(trap, "owner", attacker);
        attackers.put("trap", trap);
        final EffectPoint point = npc(EffectPoint.class, Disposition.PEACEFUL);
        setField(point, "owner", attacker);
        attackers.put("effect point", point);
        attackers.put("monster", npc(Monster.class, Disposition.MONSTER));
        attackers.put("guard", npc(Guard.class, Disposition.GUARD));
        attackers.put("escort", npc(QuestGuard.class, Disposition.ESCORT));
        attackers.put("friendly", npc(FriendlyMob.class, Disposition.FRIENDLY));
        attackers.put("defender", npc(Defender.class, Disposition.DEFENDER));
        attackers.put("itself", target);
        attackers.put("nobody", null);
        return attackers;
    }

    private void both(String field, Object ofAttacker, Object ofTarget) {
        setField(attacker, field, ofAttacker);
        setField(target, field, ofTarget);
    }

    private Map<String, Runnable> duels() {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("no duel", () -> {
            both("duelState", Duel.DUELSTATE_NODUEL, Duel.DUELSTATE_NODUEL);
            both("duelId", 0, 0);
        });
        states.put("one duel", () -> {
            both("duelState", Duel.DUELSTATE_DUELLING, Duel.DUELSTATE_DUELLING);
            both("duelId", 5, 5);
        });
        states.put("two duels", () -> {
            both("duelState", Duel.DUELSTATE_DUELLING, Duel.DUELSTATE_DUELLING);
            both("duelId", 5, 6);
        });
        return states;
    }

    private Map<String, Runnable> groups() {
        final Party shared = mock(Party.class, withSettings().stubOnly());
        when(shared.containsPlayer(attacker)).thenReturn(true);
        final Party other = mock(Party.class, withSettings().stubOnly());
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("no party", () -> both("party", null, null));
        states.put("one party", () -> both("party", shared, shared));
        states.put("two parties", () -> both("party", shared, other));
        return states;
    }

    private Map<String, Runnable> matches() {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("no match", () -> match(false, false, false, 0));
        states.put("match not started", () -> match(true, true, false, 1));
        states.put("one match", () -> match(true, true, true, 1));
        states.put("two matches", () -> match(true, true, true, 2));
        states.put("attacker in a match", () -> match(true, false, false, 1));
        return states;
    }

    private void match(boolean ofAttacker, boolean ofTarget, boolean started, int gameOfTarget) {
        both("inOlympiadMode", ofAttacker, ofTarget);
        both("olympiadStart", started, started);
        both("olympiadGameId", 1, gameOfTarget);
    }

    private Map<String, Runnable> events() {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("no event", () -> event(false, false, Team.NONE, Team.NONE));
        states.put("solo event", () -> event(true, true, Team.NONE, Team.NONE));
        states.put("one team", () -> event(true, false, Team.RED, Team.RED));
        states.put("two teams", () -> event(true, false, Team.RED, Team.BLUE));
        return states;
    }

    private void event(boolean running, boolean solo, Team ofAttacker, Team ofTarget) {
        both("onEvent", running, running);
        both("onSoloEvent", solo, solo);
        both("team", ofAttacker, ofTarget);
    }

    private Map<String, Runnable> zones() {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("field", () -> zones(Set.of(), Set.of()));
        states.put("target in peace", () -> zones(Set.of(), Set.of(ZoneId.PEACE)));
        states.put("attacker in peace", () -> zones(Set.of(ZoneId.PEACE), Set.of()));
        states.put("target in no pvp", () -> zones(Set.of(), Set.of(ZoneId.NO_PVP)));
        states.put("target in arena", () -> zones(Set.of(), Set.of(ZoneId.PVP)));
        states.put("arena", () -> zones(Set.of(ZoneId.PVP), Set.of(ZoneId.PVP)));
        states.put("siege", () -> zones(Set.of(ZoneId.PVP, ZoneId.SIEGE), Set.of(ZoneId.PVP, ZoneId.SIEGE)));
        return states;
    }

    private void zones(Set<ZoneId> ofAttacker, Set<ZoneId> ofTarget) {
        attackerZones.clear();
        attackerZones.addAll(ofAttacker);
        targetZones.clear();
        targetZones.addAll(ofTarget);
    }

    private Map<String, Runnable> clans() {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("no clans", () -> clans(null, null, 0, 0));
        states.put("target in a clan", () -> clans(null, targetClan, 0, 0));
        states.put("one clan", () -> clans(targetClan, targetClan, 0, 0));
        states.put("two clans", () -> clans(attackerClan, targetClan, 0, 0));
        states.put("one alliance", () -> clans(attackerClan, targetClan, 9, 9));
        states.put("war", () -> {
            clans(attackerClan, targetClan, 0, 0);
            when(targetClan.isAtWarWith(10)).thenReturn(true);
            when(attackerClan.isAtWarWith(20)).thenReturn(true);
        });
        states.put("war of one side", () -> {
            clans(attackerClan, targetClan, 0, 0);
            when(targetClan.isAtWarWith(10)).thenReturn(true);
        });
        states.put("two defenders", () -> siege(true, false, false));
        states.put("two attackers", () -> siege(false, true, false));
        states.put("two attackers after the first owner", () -> siege(false, true, true));
        states.put("attacker and defender", () -> {
            siege(false, false, false);
            when(siege.checkIsAttacker(attackerClan)).thenReturn(true);
            when(siege.checkIsDefender(targetClan)).thenReturn(true);
        });
        return states;
    }

    private void clans(Clan ofAttacker, Clan ofTarget, int allyOfAttacker, int allyOfTarget) {
        both("clan", ofAttacker, ofTarget);
        both("clanId", ofAttacker == null ? 0 : ofAttacker == targetClan ? 20 : 10, ofTarget == null ? 0 : 20);
        when(attackerClan.getAllyId()).thenReturn(allyOfAttacker);
        when(targetClan.getAllyId()).thenReturn(allyOfTarget);
        when(attackerClan.isAtWarWith(anyInt())).thenReturn(false);
        when(targetClan.isAtWarWith(anyInt())).thenReturn(false);
        when(targetClan.isMember(anyInt())).thenReturn(false);
        if (ofAttacker == targetClan) {
            when(targetClan.isMember(ATTACKER_ID)).thenReturn(true);
        }
        siegeHere = null;
    }

    private void siege(boolean defenders, boolean attackers, boolean firstOwnerFell) {
        clans(attackerClan, targetClan, 0, 0);
        siegeHere = siege;
        for (Clan clan : List.of(attackerClan, targetClan)) {
            when(siege.checkIsDefender(clan)).thenReturn(defenders);
            when(siege.checkIsAttacker(clan)).thenReturn(attackers);
        }
        when(castle.isFirstMidVictory()).thenReturn(firstOwnerFell);
    }

    private Map<String, Runnable> standings() {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        states.put("innocent", () -> standing(0, 0, false, false));
        states.put("flagged", () -> standing(0, 1, false, false));
        states.put("killer", () -> standing(100, 0, false, false));
        states.put("good", () -> standing(0, 0, true, false));
        states.put("evil", () -> standing(0, 0, false, true));
        return states;
    }

    private void standing(int karma, int flag, boolean good, boolean evil) {
        setField(target, "karma", karma);
        setField(target, "pvpFlag", (byte) flag);
        both("good", evil, good);
        both("evil", good, evil);
    }

    private Map<String, WorldObject> objects() {
        final Map<String, WorldObject> objects = new LinkedHashMap<>();
        objects.put("folk", npc(Folk.class, Disposition.PEACEFUL));
        final Folk pot = npc(Folk.class, Disposition.DUMMY);
        setField(pot, "autoAttackable", true);
        objects.put("dummy", pot);
        objects.put("teleporter", npc(Teleporter.class, Disposition.PEACEFUL));
        for (boolean aggressive : List.of(false, true)) {
            for (boolean fake : List.of(false, true)) {
                final Monster monster = npc(Monster.class, Disposition.MONSTER);
                setField(monster, "autoAttackable", true);
                doReturn(aggressive).when(monster).isAggressive();
                doReturn(fake).when(monster).isFakePlayer();
                doReturn(false).when(monster).isInCombat();
                objects.put("monster, aggressive " + aggressive + ", fake " + fake, monster);
            }
        }
        final Monster calm = npc(Monster.class, Disposition.PEACEFUL);
        doReturn(false).when(calm).isAggressive();
        objects.put("calmed monster", calm);
        objects.put("guard", npc(Guard.class, Disposition.GUARD));
        final QuestGuard escort = npc(QuestGuard.class, Disposition.ESCORT);
        setField(escort, QuestGuard.class, "autoAttackable", true, boolean.class);
        objects.put("escort", escort);
        objects.put("calmed escort", npc(QuestGuard.class, Disposition.PEACEFUL));
        objects.put("friendly", npc(FriendlyMob.class, Disposition.FRIENDLY));
        objects.put("artefact", npc(Artefact.class, Disposition.PEACEFUL));
        objects.put("coliseum tower", npc(UCTower.class, Disposition.FEATURE));
        objects.put("block", npc(Block.class, Disposition.MONSTER));
        objects.put("festival monster", npc(FestivalMonster.class, Disposition.MONSTER));
        for (boolean yes : List.of(false, true)) {
            final TamedBeast beast = npc(TamedBeast.class, Disposition.MONSTER);
            setField(beast, "freyaBeast", yes);
            objects.put("beast of Freya " + yes, beast);
            final SiegeFlag flag = npc(SiegeFlag.class, Disposition.FEATURE);
            doReturn(yes).when(flag).isInvul();
            objects.put("invulnerable flag " + yes, flag);
            final Trap trap = npc(Trap.class, Disposition.FEATURE);
            doReturn(yes).when(trap).canBeSeen(any());
            objects.put("seen trap " + yes, trap);
            for (boolean attacks : List.of(false, true)) {
                objects.put("tower under siege " + yes + ", attacker " + attacks, tower(yes, attacks));
                objects.put("ward in siege " + yes + ", invulnerable " + attacks, ward(yes, attacks));
                objects.put("defender in siege " + yes + ", of a fort " + attacks, defender(yes, attacks));
                objects.put("commander in siege " + yes + ", ally " + attacks, commander(yes, attacks));
                for (boolean owner : List.of(false, true)) {
                    objects.put(
                            "fort door in siege " + yes + ", hp shown " + attacks + ", owner " + owner,
                            door(yes, attacks, owner, true));
                    objects.put(
                            "castle door in siege " + yes + ", hp shown " + attacks + ", owner " + owner,
                            door(yes, attacks, owner, false));
                    objects.put(
                            "hall door in siege " + yes + ", attackable " + attacks + ", attacker " + owner,
                            hallDoor(yes, attacks, owner));
                }
            }
        }
        final Door open = real(Door.class);
        setField(open, "attackableDoor", true);
        objects.put("event door", open);
        objects.put("static object", real(StaticObject.class));
        objects.put("fence", real(Fence.class));
        objects.put("boat", real(Boat.class));
        objects.put("item", real(Item.class));
        return objects;
    }

    private static <T> T stub(Class<T> type) {
        return mock(type, withSettings().stubOnly());
    }

    private Tower tower(boolean underSiege, boolean attacks) {
        final Tower tower = npc(ControlTower.class, Disposition.FEATURE);
        final Castle ofTower = stub(Castle.class);
        final Siege around = stub(Siege.class);
        when(ofTower.getResidenceId()).thenReturn(1);
        when(ofTower.getSiege()).thenReturn(around);
        when(around.isInProgress()).thenReturn(underSiege);
        when(around.checkIsAttacker(any(Clan.class))).thenReturn(attacks);
        doReturn(ofTower).when(tower).getCastle();
        return tower;
    }

    private TerritoryWard ward(boolean active, boolean invulnerable) {
        final TerritoryWard ward = npc(TerritoryWard.class, Disposition.FEATURE);
        final Castle around = stub(Castle.class);
        final SiegeZone zone = stub(SiegeZone.class);
        when(around.getResidenceId()).thenReturn(1);
        when(around.getZone()).thenReturn(zone);
        when(zone.isActive()).thenReturn(active);
        doReturn(around).when(ward).getCastle();
        doReturn(invulnerable).when(ward).isInvul();
        return ward;
    }

    private Defender defender(boolean active, boolean ofFort) {
        final Defender defender = npc(Defender.class, Disposition.DEFENDER);
        final SiegeZone zone = stub(SiegeZone.class);
        when(zone.isActive()).thenReturn(active);
        final AbstractResidence residence = ofFort ? stub(Fort.class) : stub(Castle.class);
        when(residence.getResidenceId()).thenReturn(1);
        if (residence instanceof Fort fort) {
            when(fort.getZone()).thenReturn(zone);
        } else {
            when(((Castle) residence).getZone()).thenReturn(zone);
        }
        setField(defender, ofFort ? "fort" : "castle", residence);
        return defender;
    }

    private FortCommander commander(boolean active, boolean ally) {
        final FortCommander commander = npc(FortCommander.class, Disposition.DEFENDER);
        final Fort fort = stub(Fort.class);
        final FortSiege around = stub(FortSiege.class);
        when(fort.getResidenceId()).thenReturn(1);
        when(fort.getSiege()).thenReturn(around);
        when(around.isInProgress()).thenReturn(active);
        when(around.checkIsDefender(any())).thenReturn(ally);
        doReturn(fort).when(commander).getFort();
        return commander;
    }

    private Door door(boolean active, boolean hpShown, boolean ownedByAttacker, boolean ofFort) {
        final Door door = real(Door.class);
        final SiegeZone zone = stub(SiegeZone.class);
        when(zone.isActive()).thenReturn(active);
        final Fort fort = stub(Fort.class);
        when(fort.getResidenceId()).thenReturn(1);
        when(fort.getZone()).thenReturn(zone);
        when(fort.getOwnerClan()).thenReturn(ownedByAttacker ? attackerClan : targetClan);
        final Castle around = stub(Castle.class);
        when(around.getResidenceId()).thenReturn(1);
        when(around.getZone()).thenReturn(zone);
        when(around.getOwnerId()).thenReturn(ownedByAttacker ? 10 : 20);
        doReturn(ofFort ? fort : null).when(door).getFort();
        doReturn(ofFort ? null : around).when(door).getCastle();
        doReturn(hpShown).when(door).isShowHp();
        return door;
    }

    private Door hallDoor(boolean inSiege, boolean attackable, boolean attacks) {
        final Door door = door(true, true, false, false);
        final SiegableHall hall = stub(SiegableHall.class);
        final ClanHallSiegeEngine around = stub(ClanHallSiegeEngine.class);
        when(hall.isSiegableHall()).thenReturn(true);
        when(hall.isInSiege()).thenReturn(inSiege);
        when(hall.getSiege()).thenReturn(around);
        when(around.doorIsAutoAttackable()).thenReturn(attackable);
        when(around.checkIsAttacker(any())).thenReturn(attacks);
        setField(door, "clanHall", hall);
        return door;
    }

    private Map<String, Runnable> sieges(TerritoryWarManager wars) {
        final Map<String, Runnable> states = new LinkedHashMap<>();
        for (int state = 0; state <= 2; state++) {
            for (int side = 0; side <= 1; side++) {
                for (boolean ally : List.of(false, true)) {
                    for (boolean war : List.of(false, true)) {
                        final byte siegeState = (byte) state;
                        final int siegeSide = side;
                        states.put(
                                "state " + state + ", side " + side + ", ally " + ally + ", territory war " + war,
                                () -> {
                                    setField(attacker, "siegeState", siegeState);
                                    setField(attacker, "siegeSide", siegeSide);
                                    doReturn(ally).when(attacker).isRegisteredOnThisSiegeField(anyInt());
                                    when(wars.isAllyField(any(), anyInt())).thenReturn(ally);
                                    when(wars.isTWInProgress()).thenReturn(war);
                                });
                    }
                }
            }
        }
        return states;
    }

    @Test
    void attacksOnClick_shouldAnswerAsTheOldRules_forEveryAttackerAndObject() {
        final TerritoryWarManager wars = stub(TerritoryWarManager.class);
        final List<String> differences = new ArrayList<>();
        final int[] compared = {0, 0};
        final boolean guardsHunt = NpcConfig.GUARD_ATTACK_AGGRO_MOB;
        final boolean factions = FactionSystemConfig.FACTION_SYSTEM_ENABLED;
        final boolean factionGuards = FactionSystemConfig.FACTION_GUARDS_ENABLED;
        NpcConfig.GUARD_ATTACK_AGGRO_MOB = true;
        FactionSystemConfig.FACTION_SYSTEM_ENABLED = true;
        FactionSystemConfig.FACTION_GUARDS_ENABLED = true;
        try (MockedStatic<TerritoryWarManager> warManager = mockStatic(TerritoryWarManager.class)) {
            warManager.when(TerritoryWarManager::getInstance).thenReturn(wars);
            WorldLoopExtension.runInPass(() -> {
                clans(attackerClan, targetClan, 0, 0);
                final Map<String, Creature> attackers = attackers();
                attackers.remove("itself");
                attackers.remove("nobody");
                final Map<String, Runnable> killers = new LinkedHashMap<>();
                killers.put("innocent", () -> setField(attacker, "karma", 0));
                killers.put("killer", () -> setField(attacker, "karma", 10));
                final Map<String, Runnable> sides = new LinkedHashMap<>();
                sides.put("no side", () -> both("good", false, false));
                sides.put("good", () -> both("good", true, false));
                final Map<String, WorldObject> objects = objects();
                walk(
                        List.of(sieges(wars), killers, sides),
                        "",
                        state -> objects.forEach((object, at) -> attackers.forEach((name, by) -> {
                            final boolean old = at.isAutoAttackable(by);
                            compared[0]++;
                            compared[1] += old ? 1 : 0;
                            if ((Hostility.attacksOnClick(by, at) != old) && (differences.size() < 40)) {
                                differences.add(name + " at " + object + state + ": was " + old);
                            }
                        })));
            });
        } finally {
            NpcConfig.GUARD_ATTACK_AGGRO_MOB = guardsHunt;
            FactionSystemConfig.FACTION_SYSTEM_ENABLED = factions;
            FactionSystemConfig.FACTION_GUARDS_ENABLED = factionGuards;
        }

        System.out.println("compared " + compared[0] + " combinations, " + compared[1] + " of them an attack");
        assertThat(differences).isEmpty();
        assertThat(compared[1]).isBetween(1, compared[0] - 1);
    }

    @Test
    void attacksOnClick_shouldAnswerAsTheOldRules_forEveryAttackerAndStateOfAPlayer() {
        final boolean factions = FactionSystemConfig.FACTION_SYSTEM_ENABLED;
        final boolean factionGuards = FactionSystemConfig.FACTION_GUARDS_ENABLED;
        final String evilTeam = FactionSystemConfig.FACTION_EVIL_TEAM_NAME;
        final String goodTeam = FactionSystemConfig.FACTION_GOOD_TEAM_NAME;
        final boolean guardsHunt = NpcConfig.GUARD_ATTACK_AGGRO_MOB;
        FactionSystemConfig.FACTION_SYSTEM_ENABLED = true;
        FactionSystemConfig.FACTION_GUARDS_ENABLED = true;
        FactionSystemConfig.FACTION_EVIL_TEAM_NAME = "evil";
        FactionSystemConfig.FACTION_GOOD_TEAM_NAME = "good";
        final SiegeManager sieges = mock(SiegeManager.class, withSettings().stubOnly());
        when(sieges.getSiege(anyInt(), anyInt(), anyInt())).thenAnswer(_ -> siegeHere);
        when(sieges.getSiege(any(WorldObject.class))).thenAnswer(_ -> siegeHere);
        final CastleManager castles = mock(CastleManager.class, withSettings().stubOnly());
        when(castles.getCastleById(anyInt())).thenReturn(castle);
        final List<String> differences = new ArrayList<>();
        final int[] compared = {0, 0};
        try (MockedStatic<SiegeManager> siegeManager = mockStatic(SiegeManager.class);
                MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class)) {
            siegeManager.when(SiegeManager::getInstance).thenReturn(sieges);
            castleManager.when(CastleManager::getInstance).thenReturn(castles);
            WorldLoopExtension.runInPass(() -> {
                setField(target, "location", new Location(0, 0, 0));
                doReturn(false).when(target).isGM();
                final Map<String, Creature> attackers = attackers();
                walk(
                        List.of(duels(), groups(), matches(), events(), zones(), clans(), standings()),
                        "",
                        state -> attackers.forEach((name, by) -> {
                            final boolean old = target.isAutoAttackable(by);
                            compared[0]++;
                            compared[1] += old ? 1 : 0;
                            if ((Hostility.attacksOnClick(by, target) != old) && (differences.size() < 20)) {
                                differences.add(name + state + ": was " + old);
                            }
                        }));
            });
        } finally {
            FactionSystemConfig.FACTION_SYSTEM_ENABLED = factions;
            FactionSystemConfig.FACTION_GUARDS_ENABLED = factionGuards;
            FactionSystemConfig.FACTION_EVIL_TEAM_NAME = evilTeam;
            FactionSystemConfig.FACTION_GOOD_TEAM_NAME = goodTeam;
            NpcConfig.GUARD_ATTACK_AGGRO_MOB = guardsHunt;
        }

        System.out.println("compared " + compared[0] + " combinations, " + compared[1] + " of them an attack");
        assertThat(differences).isEmpty();
        assertThat(compared[1]).isBetween(1, compared[0] - 1);
    }

    private static void walk(List<Map<String, Runnable>> axes, String state, Consumer<String> check) {
        if (axes.isEmpty()) {
            check.accept(state);
            return;
        }
        axes.getFirst().forEach((name, set) -> {
            set.run();
            walk(axes.subList(1, axes.size()), state + ", " + name, check);
        });
    }
}
