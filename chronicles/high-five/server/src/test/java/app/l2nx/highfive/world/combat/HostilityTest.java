/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Tower;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.instance.Artefact;
import app.l2nx.highfive.entity.actor.instance.ControlTower;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.FriendlyMob;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.Teleporter;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HostilityTest {
    private static final int FORT_ID = 101;
    private static final int ATTACKER_ID = 1;
    private static final int TARGET_ID = 2;

    private final Set<ZoneId> attackerZones = EnumSet.noneOf(ZoneId.class);
    private final Set<ZoneId> servitorZones = EnumSet.noneOf(ZoneId.class);
    private final Set<ZoneId> targetZones = EnumSet.noneOf(ZoneId.class);
    private final Clan attackerClan = clan();
    private final Clan targetClan = clan();
    private final Siege siege = mock(Siege.class, withSettings().stubOnly());
    private final Castle castle = mock(Castle.class, withSettings().stubOnly());
    private final Player attacker = player(ATTACKER_ID, attackerZones);
    private final Player target = player(TARGET_ID, targetZones);
    private final SiegeManager sieges = mock(SiegeManager.class);
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final MockedStatic<TerritoryWarManager> warManager = mockStatic(TerritoryWarManager.class);
    private final MockedStatic<SiegeManager> siegeManager = mockStatic(SiegeManager.class);
    private final MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
    private final boolean factions = FactionSystemConfig.FACTION_SYSTEM_ENABLED;
    private final boolean factionGuards = FactionSystemConfig.FACTION_GUARDS_ENABLED;
    private final String evilTeam = FactionSystemConfig.FACTION_EVIL_TEAM_NAME;
    private final String goodTeam = FactionSystemConfig.FACTION_GOOD_TEAM_NAME;
    private final boolean guardsHunt = NpcConfig.GUARD_ATTACK_AGGRO_MOB;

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

    @BeforeEach
    void setUp() {
        FactionSystemConfig.FACTION_SYSTEM_ENABLED = true;
        FactionSystemConfig.FACTION_GUARDS_ENABLED = true;
        FactionSystemConfig.FACTION_EVIL_TEAM_NAME = "evil";
        FactionSystemConfig.FACTION_GOOD_TEAM_NAME = "good";
        NpcConfig.GUARD_ATTACK_AGGRO_MOB = true;
        warManager.when(TerritoryWarManager::getInstance).thenReturn(war);
        siegeManager.when(SiegeManager::getInstance).thenReturn(sieges);
        when(siege.getCastle()).thenReturn(castle);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(1)).thenReturn(castle);
        castleManager.when(CastleManager::getInstance).thenReturn(castles);
        setField(target, "location", new Location(0, 0, 0));
        doReturn(false).when(target).isGM();
        both("team", Team.NONE, Team.NONE);
    }

    @AfterEach
    void tearDown() {
        warManager.close();
        siegeManager.close();
        castleManager.close();
        FactionSystemConfig.FACTION_SYSTEM_ENABLED = factions;
        FactionSystemConfig.FACTION_GUARDS_ENABLED = factionGuards;
        FactionSystemConfig.FACTION_EVIL_TEAM_NAME = evilTeam;
        FactionSystemConfig.FACTION_GOOD_TEAM_NAME = goodTeam;
        NpcConfig.GUARD_ATTACK_AGGRO_MOB = guardsHunt;
    }

    private void both(String field, Object ofAttacker, Object ofTarget) {
        setField(attacker, field, ofAttacker);
        setField(target, field, ofTarget);
    }

    enum Fact {
        FLAGGED(t -> setField(t.target, "pvpFlag", (byte) 1)),
        KILLER(t -> setField(t.target, "karma", 100)),
        HIDDEN_GM(t -> {
            doReturn(true).when(t.target).isGM();
            doReturn(true).when(t.target).isInvisible();
        }),
        ONE_DUEL(t -> {
            WorldLoopExtension.runInPass(() -> {
                Duels.begin(t.attacker, 5);
                Duels.begin(t.target, 5);
            });
        }),
        ONE_PARTY(t -> {
            final Party party = mock(Party.class);
            when(party.containsPlayer(t.attacker)).thenReturn(true);
            t.both("party", party, party);
        }),
        ONE_CHANNEL(t -> {
            final CommandChannel channel = mock(CommandChannel.class);
            final Party attackers = mock(Party.class);
            final Party targets = mock(Party.class);
            for (Party party : List.of(attackers, targets)) {
                when(party.isInCommandChannel()).thenReturn(true);
                when(party.getCommandChannel()).thenReturn(channel);
            }
            t.both("party", attackers, targets);
        }),
        MATCH_NOT_STARTED(t -> t.match(1, false)),
        ONE_MATCH(t -> t.match(1, true)),
        TWO_MATCHES(t -> t.match(2, true)),
        SOLO_EVENT(t -> {
            t.both("onEvent", true, true);
            t.both("onSoloEvent", true, true);
        }),
        ONE_TEAM(t -> {
            t.both("onEvent", true, true);
            t.both("team", Team.RED, Team.RED);
        }),
        TWO_TEAMS(t -> {
            t.both("onEvent", true, true);
            t.both("team", Team.RED, Team.BLUE);
        }),
        TARGET_IN_PEACE(t -> t.targetZones.add(ZoneId.PEACE)),
        ATTACKER_IN_PEACE(t -> t.attackerZones.add(ZoneId.PEACE)),
        ARENA(t -> {
            t.attackerZones.add(ZoneId.PVP);
            t.targetZones.add(ZoneId.PVP);
        }),
        SIEGE_ZONE(t -> {
            t.attackerZones.addAll(Set.of(ZoneId.PVP, ZoneId.SIEGE));
            t.targetZones.addAll(Set.of(ZoneId.PVP, ZoneId.SIEGE));
        }),
        ONE_CLAN(t -> {
            t.both("clan", t.targetClan, t.targetClan);
            when(t.targetClan.isMember(ATTACKER_ID)).thenReturn(true);
        }),
        TWO_CLANS(t -> t.both("clan", t.attackerClan, t.targetClan)),
        ONE_ALLIANCE(t -> {
            when(t.attackerClan.getAllyId()).thenReturn(9);
            when(t.targetClan.getAllyId()).thenReturn(9);
        }),
        CLAN_WAR(t -> {
            when(t.attackerClan.isAtWarWith(anyInt())).thenReturn(true);
            when(t.targetClan.isAtWarWith(anyInt())).thenReturn(true);
        }),
        WAR_OF_ONE_SIDE(t -> when(t.targetClan.isAtWarWith(anyInt())).thenReturn(true)),
        BOTH_DEFEND(t -> {
            SIEGE_ZONE.set.accept(t);
            when(t.sieges.getSiege(any(WorldObject.class))).thenReturn(t.siege);
            when(t.siege.checkIsDefender(any())).thenReturn(true);
        }),
        BOTH_ATTACK(t -> {
            SIEGE_ZONE.set.accept(t);
            when(t.sieges.getSiege(any(WorldObject.class))).thenReturn(t.siege);
            when(t.siege.checkIsAttacker(any(Clan.class))).thenReturn(true);
        }),
        ONE_TERRITORY(t -> t.territories(81, 81)),
        TWO_TERRITORIES(t -> t.territories(81, 82)),
        CASTLE_FELL(t -> {
            when(t.castle.isFirstMidVictory()).thenReturn(true);
            when(t.castle.getOwner()).thenReturn(mock(Clan.class));
        }),
        TWO_FACTIONS(t -> {
            t.both("good", true, false);
            t.both("evil", false, true);
        });

        private final Consumer<HostilityTest> set;

        Fact(Consumer<HostilityTest> set) {
            this.set = set;
        }
    }

    private void territories(int ofAttacker, int ofTarget) {
        Fact.SIEGE_ZONE.set.accept(this);
        when(war.isTWInProgress()).thenReturn(true);
        when(war.getRegisteredTerritoryId(attacker)).thenReturn(ofAttacker);
        when(war.getRegisteredTerritoryId(target)).thenReturn(ofTarget);
    }

    private void match(int gameOfTarget, boolean started) {
        both("inOlympiadMode", true, true);
        both("olympiadStart", started, started);
        both("olympiadGameId", 1, gameOfTarget);
    }

    private boolean attacks(Creature by, Fact... facts) {
        for (Fact fact : facts) {
            fact.set.accept(this);
        }
        return WorldLoopExtension.callInPass(() -> Hostility.attacksOnClick(by, target));
    }

    private Servitor servitor() {
        final Servitor servitor = real(Servitor.class);
        setField(servitor, "owner", attacker);
        setField(servitor, "objectId", 4);
        setField(servitor, "team", Team.NONE);
        doAnswer(call -> servitorZones.contains(call.<ZoneId>getArgument(0)))
                .when(servitor)
                .isInsideZone(any());
        return servitor;
    }

    static Stream<Arguments> players() {
        return Stream.of(
                rule("an innocent player is no target", false),
                rule("a flagged player is one", true, Fact.FLAGGED),
                rule("a player killer is one", true, Fact.KILLER),
                rule("a hidden GM is none", false, Fact.HIDDEN_GM, Fact.KILLER),
                rule("a duel comes before the party", true, Fact.ONE_DUEL, Fact.ONE_PARTY),
                rule("a duel comes before a peace zone", true, Fact.ONE_DUEL, Fact.TARGET_IN_PEACE),
                rule("the party comes before karma", false, Fact.ONE_PARTY, Fact.KILLER),
                rule("the command channel comes before karma", false, Fact.ONE_CHANNEL, Fact.KILLER),
                rule("a duel comes before the command channel", true, Fact.ONE_DUEL, Fact.ONE_CHANNEL),
                rule("the party comes before the olympiad", false, Fact.ONE_PARTY, Fact.ONE_MATCH),
                rule("opponents of a running match", true, Fact.ONE_MATCH),
                rule("opponents of a match in one command channel", true, Fact.ONE_MATCH, Fact.ONE_CHANNEL),
                rule("no attack before the match starts", false, Fact.MATCH_NOT_STARTED, Fact.FLAGGED),
                rule("a player of another match", false, Fact.TWO_MATCHES, Fact.FLAGGED),
                rule("everybody in a solo event", true, Fact.SOLO_EVENT),
                rule("the own team of an event", false, Fact.ONE_TEAM, Fact.KILLER),
                rule("the other team, in a peace zone too", true, Fact.TWO_TEAMS, Fact.TARGET_IN_PEACE),
                rule("a target in a peace zone", false, Fact.TARGET_IN_PEACE, Fact.KILLER),
                rule("an attacker in a peace zone", false, Fact.ATTACKER_IN_PEACE, Fact.KILLER),
                rule("clans at war", true, Fact.TWO_CLANS, Fact.CLAN_WAR),
                rule("a war of one side", false, Fact.TWO_CLANS, Fact.WAR_OF_ONE_SIDE),
                rule("the own clan, a killer too", false, Fact.ONE_CLAN, Fact.KILLER),
                rule("the own alliance, a killer too", false, Fact.TWO_CLANS, Fact.ONE_ALLIANCE, Fact.KILLER),
                rule("the own clan in an arena", true, Fact.ONE_CLAN, Fact.ARENA),
                rule("the own clan in a siege zone", false, Fact.ONE_CLAN, Fact.SIEGE_ZONE),
                rule("a stranger in a siege zone", true, Fact.TWO_CLANS, Fact.SIEGE_ZONE),
                rule("two defenders, at war too", false, Fact.TWO_CLANS, Fact.BOTH_DEFEND, Fact.CLAN_WAR),
                rule("two attackers", false, Fact.TWO_CLANS, Fact.BOTH_ATTACK),
                rule("two attackers after the castle fell", true, Fact.TWO_CLANS, Fact.BOTH_ATTACK, Fact.CASTLE_FELL),
                rule(
                        "two members of one territory, at war too",
                        false,
                        Fact.TWO_CLANS,
                        Fact.ONE_TERRITORY,
                        Fact.CLAN_WAR),
                rule("members of two territories", true, Fact.TWO_CLANS, Fact.TWO_TERRITORIES),
                rule("the other faction", true, Fact.TWO_FACTIONS));
    }

    private static Arguments rule(String name, boolean attacks, Fact... facts) {
        return Arguments.argumentSet(name, attacks, facts);
    }

    static Stream<Arguments> summons() {
        return Stream.of(
                rule("of a stranger at an innocent player", false),
                rule("in the duel of its master", true, Fact.ONE_DUEL),
                rule("of a master in a peace zone", false, Fact.ATTACKER_IN_PEACE, Fact.KILLER),
                rule("before the match of its master starts", false, Fact.MATCH_NOT_STARTED, Fact.FLAGGED),
                rule("of a party member at a killer", false, Fact.ONE_PARTY, Fact.KILLER),
                rule("of a channel member at a killer", false, Fact.ONE_CHANNEL, Fact.KILLER),
                rule("of a clan member at a killer", false, Fact.ONE_CLAN, Fact.KILLER),
                rule("of an ally at a killer", false, Fact.TWO_CLANS, Fact.ONE_ALLIANCE, Fact.KILLER));
    }

    static Stream<Arguments> npcs() {
        return Stream.of(
                Arguments.of(Monster.class, Disposition.MONSTER, true, true),
                Arguments.of(Guard.class, Disposition.GUARD, false, true),
                Arguments.of(QuestGuard.class, Disposition.ESCORT, false, true),
                Arguments.of(FriendlyMob.class, Disposition.FRIENDLY, false, false));
    }

    @Nested
    class AttacksOnClick {
        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.world.combat.HostilityTest#players")
        void attacksOnClick_shouldFollowTheFirstRuleThatApplies_whenAPlayerClicksAPlayer(
                boolean expected, Fact... facts) {
            assertThat(attacks(attacker, facts)).isEqualTo(expected);
        }

        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.world.combat.HostilityTest#summons")
        void attacksOnClick_shouldFollowTheFirstRuleThatApplies_whenTheAttackerIsASummon(
                boolean expected, Fact... facts) {
            assertThat(attacks(servitor(), facts)).isEqualTo(expected);
        }

        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.world.combat.HostilityTest#npcs")
        void attacksOnClick_shouldFollowTheDisposition_whenAnNpcAttacks(
                Class<? extends Npc> type, Disposition disposition, boolean innocent, boolean killer) {
            assertThat(attacks(npc(type, disposition))).isEqualTo(innocent);
            assertThat(attacks(npc(type, disposition), Fact.KILLER)).isEqualTo(killer);
        }
    }

    static Stream<Arguments> dispositions() {
        return Stream.of(
                Arguments.of(Folk.class, Disposition.PEACEFUL, false, false, false, false),
                Arguments.of(Teleporter.class, Disposition.PEACEFUL, false, false, true, false),
                Arguments.of(Folk.class, Disposition.DUMMY, true, true, true, false),
                Arguments.of(Monster.class, Disposition.MONSTER, true, true, false, true),
                Arguments.of(Guard.class, Disposition.GUARD, false, false, true, true),
                Arguments.of(QuestGuard.class, Disposition.ESCORT, false, false, true, true),
                Arguments.of(QuestGuard.class, Disposition.PEACEFUL, false, false, false, false),
                Arguments.of(FriendlyMob.class, Disposition.FRIENDLY, false, true, false, true),
                Arguments.of(Artefact.class, Disposition.PEACEFUL, false, false, false, false),
                Arguments.of(UCTower.class, Disposition.FEATURE, true, true, true, true));
    }

    @Nested
    class Npcs {
        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.world.combat.HostilityTest#dispositions")
        void npc_shouldBeAttackedAndHarmed_asItsDispositionSays(
                Class<? extends Npc> type,
                Disposition disposition,
                boolean byAPlayer,
                boolean byAKiller,
                boolean byAMonster,
                boolean harmed) {
            final Npc npc = npc(type, disposition);
            doReturn(false).when(npc).isInCombat();
            final Creature monster = npc(Monster.class, Disposition.MONSTER);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.attacksOnClick(attacker, npc)).isEqualTo(byAPlayer);
                assertThat(Hostility.attacksOnClick(monster, npc)).isEqualTo(byAMonster);
                assertThat(Hostility.takesDamage(npc)).isEqualTo(harmed);
                setField(attacker, "karma", 100);
                assertThat(Hostility.attacksOnClick(attacker, npc)).isEqualTo(byAKiller);
            });
        }

        @Test
        void siegeObjects_shouldBeAttackedByAttackersOfARunningSiegeOnly() {
            final Tower tower = npc(ControlTower.class, Disposition.FEATURE);
            doReturn(castle).when(tower).getCastle();
            when(castle.getResidenceId()).thenReturn(1);
            when(castle.getSiege()).thenReturn(siege);
            when(siege.checkIsAttacker(attackerClan)).thenReturn(true);
            setField(attacker, "clan", attackerClan);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.attacksOnClick(attacker, tower)).isFalse();
                assertThat(Hostility.mayAttack(tower)).isFalse();
                when(siege.isInProgress()).thenReturn(true);
                assertThat(Hostility.attacksOnClick(attacker, tower)).isTrue();
                assertThat(Hostility.mayAttack(tower)).isTrue();
                setField(attacker, "clan", targetClan);
                assertThat(Hostility.attacksOnClick(attacker, tower)).isFalse();
            });
        }

        @Test
        void door_shouldBeAttackedDuringTheSiege_butNotByItsOwner() {
            final Door door = real(Door.class);
            final SiegeZone zone = mock(SiegeZone.class);
            doReturn(null).when(door).getFort();
            doReturn(castle).when(door).getCastle();
            doReturn(true).when(door).isShowHp();
            when(castle.getResidenceId()).thenReturn(1);
            when(castle.getZone()).thenReturn(zone);
            when(castle.getOwnerId()).thenReturn(20);
            when(attackerClan.getId()).thenReturn(10);
            when(targetClan.getId()).thenReturn(20);
            setField(attacker, "clan", attackerClan);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.attacksOnClick(attacker, door)).isFalse();
                when(zone.isActive()).thenReturn(true);
                assertThat(Hostility.attacksOnClick(attacker, door)).isTrue();
                assertThat(Hostility.attacksOnClick(npc(Monster.class, Disposition.MONSTER), door))
                        .isFalse();
                setField(attacker, "clan", targetClan);
                assertThat(Hostility.attacksOnClick(attacker, door)).isFalse();
            });
        }
    }

    @Nested
    class AggressiveTo {
        @Test
        void aggressiveTo_shouldBeTheKillerOnly_whenAGuardLooksForATarget() {
            assertThat(attacksAlone(npc(Guard.class, Disposition.GUARD))).isFalse();
            assertThat(attacksAlone(npc(Guard.class, Disposition.GUARD), Fact.KILLER))
                    .isTrue();
            assertThat(attacksAlone(npc(FriendlyMob.class, Disposition.FRIENDLY), Fact.KILLER))
                    .isTrue();
        }

        @Test
        void aggressiveTo_shouldBeEveryPlayerOutsideTown_whenTheMonsterIsAggressive() {
            final Monster monster = npc(Monster.class, Disposition.MONSTER);
            doReturn(false).when(monster).isChampion();
            doReturn(false).when(monster).isAggressive();
            assertThat(attacksAlone(monster, Fact.KILLER)).isFalse();

            doReturn(true).when(monster).isAggressive();
            assertThat(attacksAlone(monster)).isTrue();
            targetZones.add(ZoneId.PEACE);
            targetZones.add(ZoneId.NO_PVP);
            assertThat(attacksAlone(monster)).isEqualTo(NpcConfig.ALT_MOB_AGRO_IN_PEACEZONE);
        }

        @Test
        void aggressiveTo_shouldBeAggressiveMonsters_whenAGuardMayHunt() {
            final Monster monster = npc(Monster.class, Disposition.MONSTER);
            doReturn(true).when(monster).isAggressive();
            final Guard guard = npc(Guard.class, Disposition.GUARD);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.aggressiveTo(guard, monster)).isTrue();
                doReturn(false).when(monster).isAggressive();
                assertThat(Hostility.aggressiveTo(guard, monster)).isFalse();
            });
        }

        private boolean attacksAlone(Attackable npc, Fact... facts) {
            for (Fact fact : facts) {
                fact.set.accept(HostilityTest.this);
            }
            return WorldLoopExtension.callInPass(() -> Hostility.aggressiveTo(npc, target));
        }
    }

    @Nested
    class PeaceZones {
        @Test
        void attacksOnClick_shouldBeFalse_whenTheSummonOrItsMasterIsInAPeaceZone() {
            final Servitor servitor = servitor();
            Fact.KILLER.set.accept(HostilityTest.this);
            setField(attacker, "karma", 100);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.attacksOnClick(servitor, target)).isTrue();
                assertThat(Hostility.attacksOnClick(target, servitor)).isTrue();
                servitorZones.add(ZoneId.PEACE);
                assertThat(Hostility.attacksOnClick(servitor, target)).isFalse();
                assertThat(Hostility.attacksOnClick(target, servitor)).isFalse();
                servitorZones.clear();
                attackerZones.add(ZoneId.PEACE);
                assertThat(Hostility.attacksOnClick(servitor, target)).isFalse();
                assertThat(Hostility.attacksOnClick(target, servitor)).isFalse();
            });
        }
    }

    @Nested
    class TakesDamage {
        @ParameterizedTest
        @EnumSource(
                value = Disposition.class,
                names = {"PEACEFUL", "MONSTER"})
        void damage_shouldReachTheListeners_onlyWhenItTakesHp(Disposition disposition) {
            final EventDispatcher events = mock(EventDispatcher.class);
            final Npc npc = npc(Folk.class, disposition);
            try (MockedStatic<EventDispatcher> dispatcher = mockStatic(EventDispatcher.class)) {
                dispatcher.when(EventDispatcher::getInstance).thenReturn(events);

                WorldLoopExtension.runInPass(() -> npc.notifyDamageReceived(100, attacker, null, false, false));
            }

            verify(events, times(disposition.isHarmed() ? 1 : 0))
                    .hasListener(EventType.ON_CREATURE_DAMAGE_DEALT, attacker);
        }

        @ParameterizedTest
        @EnumSource(
                value = Disposition.class,
                names = {"PEACEFUL", "MONSTER"})
        void hit_shouldHaveNoConsequence_whenTheTargetTakesNoDamage(Disposition disposition) {
            final Monster hitting = mock(Monster.class);
            doCallRealMethod()
                    .when(hitting)
                    .onHitTimer(any(), anyInt(), anyBoolean(), anyBoolean(), anyByte(), anyBoolean(), anyBoolean());
            when(hitting.getAI()).thenReturn(mock(CreatureAI.class));
            when(hitting.isInSurroundingRegion(any())).thenReturn(true);
            when(hitting.isSpawned()).thenReturn(true);
            when(hitting.isInWorldWith(any())).thenReturn(true);
            setField(hitting, "triggerSkills", new Int2ObjectOpenHashMap<>());
            final Folk hit = mock(Folk.class);
            when(hit.getDisposition()).thenReturn(disposition);
            when(hit.isRaid()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> hitting.onHitTimer(hit, 100, false, false, (byte) 0, false, false));

            verify(hit, times(disposition.isHarmed() ? 1 : 0)).reduceCurrentHp(100, hitting, null);
            verify(hitting).sendDamageMessage(hit, disposition.isHarmed() ? 100 : 0, false, false, false);
        }

        @ParameterizedTest(name = "the attacker is still there: {0}")
        @ValueSource(booleans = {true, false})
        void hit_shouldBeLost_whenOneOfTheTwoLeftTheWorld(boolean attackerIsThere) {
            // Each check alone, as if the other let the hit through.
            final Monster hitting = mock(Monster.class);
            doCallRealMethod()
                    .when(hitting)
                    .onHitTimer(any(), anyInt(), anyBoolean(), anyBoolean(), anyByte(), anyBoolean(), anyBoolean());
            when(hitting.getAI()).thenReturn(mock(CreatureAI.class));
            when(hitting.isInSurroundingRegion(any())).thenReturn(true);
            when(hitting.isSpawned()).thenReturn(attackerIsThere);
            when(hitting.isInWorldWith(any())).thenReturn(!attackerIsThere);
            setField(hitting, "triggerSkills", new Int2ObjectOpenHashMap<>());
            final Folk hit = mock(Folk.class);
            when(hit.getDisposition()).thenReturn(Disposition.MONSTER);

            WorldLoopExtension.runInPass(() -> hitting.onHitTimer(hit, 100, false, false, (byte) 0, false, false));

            verify(hit, never()).reduceCurrentHp(anyDouble(), any(), any());
        }
    }

    @Nested
    class Skills {
        private final Skill skill = mock(Skill.class);

        @BeforeEach
        void setUp() {
            when(skill.hasNegativeEffect()).thenReturn(true);
        }

        @Test
        void harmfulSkill_shouldSpareTheOpponent_untilTheMatchStarts() {
            assertThat(harms(Fact.MATCH_NOT_STARTED)).containsExactly(false, false);
            assertThat(harms(Fact.ONE_MATCH)).containsExactly(true, true);
        }

        private List<Boolean> harms(Fact fact) {
            fact.set.accept(HostilityTest.this);
            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.canSee(attacker, target)).thenReturn(true);
                return WorldLoopExtension.callInPass(() -> List.of(
                        Skill.checkForAreaOffensiveSkills(attacker, target, skill, true),
                        attacker.checkPvpSkill(target, skill)));
            }
        }
    }

    @Nested
    class SiegeAllies {
        @BeforeEach
        void setUp() {
            Fact.SIEGE_ZONE.set.accept(HostilityTest.this);
            when(sieges.getSiege(any(WorldObject.class))).thenReturn(siege);
            when(castle.getOwner()).thenReturn(mock(Clan.class));
        }

        @Test
        void areSiegeAllies_shouldHoldBothWays_whenOneOfThemHasJustLeftTheCastle() {
            both("clan", attackerClan, targetClan);
            register(List.of(attackerClan, targetClan), List.of());
            when(sieges.getSiege(attacker)).thenReturn(null);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areSiegeAllies(attacker, target)).isTrue();
                assertThat(Hostility.areSiegeAllies(target, attacker)).isTrue();
            });
        }

        @Test
        void areOnOneSiegeSide_shouldGoByTheRegistration_whereACastleIsUnderSiege() {
            both("clan", attackerClan, targetClan);
            // A fort siege that started meanwhile has overwritten the stored state.
            both("siegeState", (byte) 1, (byte) 1);
            both("siegeSide", FORT_ID, FORT_ID);
            register(List.of(attackerClan, targetClan), List.of());

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isTrue();
                when(castle.isFirstMidVictory()).thenReturn(true);
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isFalse();
            });
        }

        @Test
        void areOnOneSiegeSide_shouldGoByTheTerritory_duringATerritoryWar() {
            Fact.TWO_TERRITORIES.set.accept(HostilityTest.this);
            when(sieges.getSiege(any(WorldObject.class))).thenReturn(null);
            both("siegeState", (byte) 1, (byte) 1);
            both("siegeSide", 81, 81);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isFalse();
                assertThat(Hostility.areOnOneSiegeSide(attacker, attacker)).isTrue();
            });
        }

        @ParameterizedTest
        @CsvSource({
            "1, 1, 101, 101, true",
            "1, 2, 101, 101, false",
            "1, 1, 101, 102, false",
            "0, 0, 101, 101, false",
            "1, 1, 1, 1, false"
        })
        void areOnOneSiegeSide_shouldCompareStateAndSide_outsideACastle(
                byte state, byte otherState, int side, int otherSide, boolean expected) {
            when(sieges.getSiege(any(WorldObject.class))).thenReturn(null);
            both("siegeState", state, otherState);
            both("siegeSide", side, otherSide);

            assertThat(WorldLoopExtension.callInPass(() -> Hostility.areOnOneSiegeSide(attacker, target)))
                    .isEqualTo(expected);
        }

        @Test
        void areOnOneSiegeSide_shouldGoByTheStoredSide_inTheSiegeOfAFort() {
            when(sieges.getSiege(any(WorldObject.class))).thenReturn(null);
            both("siegeState", (byte) 1, (byte) 1);
            both("siegeSide", FORT_ID, FORT_ID);

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isTrue();
                assertThat(Hostility.areSiegeAllies(attacker, target)).isFalse();
                setField(target, "siegeState", (byte) 2);
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isFalse();
                setField(target, "siegeState", (byte) 1);
                attackerZones.clear();
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isTrue();
                targetZones.clear();
                assertThat(Hostility.areOnOneSiegeSide(attacker, target)).isFalse();
            });
        }

        @Test
        void areSiegeAllies_shouldTurnAttackersIntoEnemies_whenTheCastleFalls() {
            both("clan", attackerClan, targetClan);
            register(List.of(attackerClan, targetClan), List.of());

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areSiegeAllies(attacker, target)).isTrue();
                when(castle.isFirstMidVictory()).thenReturn(true);
                register(List.of(targetClan), List.of(attackerClan));
                assertThat(Hostility.areSiegeAllies(attacker, target)).isFalse();
            });
        }

        @Test
        void areSiegeAllies_shouldTurnTheFormerDefenderIntoAnEnemy_ofItsOldAllyAndOfTheOtherAttackers() {
            both("clan", attackerClan, targetClan);
            register(List.of(), List.of(attackerClan, targetClan));

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areSiegeAllies(attacker, target)).isTrue();
                when(castle.isFirstMidVictory()).thenReturn(true);
                register(List.of(attackerClan, targetClan), List.of());
                assertThat(Hostility.areSiegeAllies(attacker, target)).isFalse();
            });
        }

        @Test
        void areSiegeAllies_shouldFollowTheClan_whenThePlayerJoinsOrLeavesItDuringTheSiege() {
            both("clan", null, targetClan);
            register(List.of(attackerClan, targetClan), List.of());

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areSiegeAllies(attacker, target)).isFalse();
                setField(attacker, "clan", attackerClan);
                assertThat(Hostility.areSiegeAllies(attacker, target)).isTrue();
                setField(attacker, "clan", null);
                assertThat(Hostility.areSiegeAllies(attacker, target)).isFalse();
            });
        }

        private void register(List<Clan> attackers, List<Clan> defenders) {
            for (Clan clan : List.of(attackerClan, targetClan)) {
                when(siege.checkIsAttacker(clan)).thenReturn(attackers.contains(clan));
                when(siege.checkIsDefender(clan)).thenReturn(defenders.contains(clan));
            }
        }

        @Test
        void areSiegeAllies_shouldHoldBothWays_whenOneOfThemStandsOutsideTheSiegeZone() {
            Fact.ONE_TERRITORY.set.accept(HostilityTest.this);
            attackerZones.clear();

            WorldLoopExtension.runInPass(() -> {
                assertThat(Hostility.areSiegeAllies(attacker, target)).isTrue();
                assertThat(Hostility.areSiegeAllies(target, attacker)).isTrue();
                targetZones.clear();
                assertThat(Hostility.areSiegeAllies(attacker, target)).isFalse();
            });
        }
    }
}
