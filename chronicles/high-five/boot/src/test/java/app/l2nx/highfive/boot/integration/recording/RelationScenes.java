/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.clan.ClanDepartures;
import app.l2nx.highfive.clan.ClanLeadership;
import app.l2nx.highfive.clan.ClanWars;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.ClassUtils;

/** Each event that changes what players are to each other. Nobody looks different for its sake, so somebody has to tell the others. */
public final class RelationScenes {
    private static final int OLYMPIAD_GAME = 7;
    private static final int BIG_CLAN = 40;

    /** Four who stand together and see each other. */
    private record Four(Player hero, Player mate, Player rival, Player stranger) {
        private List<Player> all() {
            return List.of(hero, mate, rival, stranger);
        }
    }

    /** @param before what is so already when the scene begins */
    private record Event(Consumer<Four> before, Consumer<Four> happens) {}

    private RelationScenes() {}

    public static Map<String, Consumer<RecordedFight>> all() {
        final Map<String, Event> events = new LinkedHashMap<>();
        events.put("a party forms", new Event(_ -> {}, four -> party(four.hero, four.mate)));
        events.put(
                "a party gets a third member",
                new Event(four -> party(four.hero, four.mate), four -> four.rival.joinParty(four.hero.getParty())));
        events.put(
                "a party loses its leader",
                new Event(four -> party(four.hero, four.mate, four.rival), four -> four.hero.leaveParty()));
        events.put("a party breaks up", new Event(four -> party(four.hero, four.mate), four -> four.mate.leaveParty()));
        events.put(
                "a party joins a command channel",
                new Event(
                        RelationScenes::twoPartiesWithAFlag,
                        four -> new CommandChannel(four.hero).addParty(four.rival.getParty())));
        events.put(
                "a party leaves a command channel",
                new Event(
                        four -> {
                            twoPartiesWithAFlag(four);
                            new CommandChannel(four.hero).addParty(four.rival.getParty());
                        },
                        four -> four.hero.getParty().getCommandChannel().removeParty(four.rival.getParty())));
        events.put(
                "a duel is fought",
                new Event(_ -> {}, four -> DuelManager.getInstance().addDuel(four.hero, four.rival, 0)));
        events.put(
                "a player joins a clan",
                new Event(four -> clanOf(four.hero), four -> joins(four.mate, four.hero.getClan(), 0)));
        events.put(
                "a player joins the academy of a clan at war",
                new Event(
                        four -> war(clanOf(four.hero), clanOf(four.rival)),
                        four -> joins(four.mate, four.hero.getClan(), Clan.SUBUNIT_ACADEMY)));
        events.put(
                "a player leaves a clan",
                new Event(
                        four -> clanOf(four.hero).addClanMember(four.mate, 0),
                        four -> ClanDepartures.takeOut(four.hero.getClan(), four.mate, 0)));
        events.put(
                "a clan gets another leader",
                new Event(
                        four -> clanOf(four.hero).addClanMember(four.mate, 0),
                        four -> ClanLeadership.change(
                                four.hero.getClan(), four.hero.getClan().getClanMember(four.mate.getObjectId()))));
        events.put(
                "a war begins",
                new Event(
                        four -> {
                            clanOf(four.hero);
                            clanOf(four.rival);
                        },
                        four -> ClanWars.declare(four.hero.getClan(), four.rival.getClan())));
        events.put(
                "a clan enters an alliance",
                new Event(
                        four -> {
                            ally(clanOf(four.hero), four.hero.getClan());
                            clanOf(four.rival);
                        },
                        four -> ReflectionTestUtils.invokeMethod(
                                Alliances.class,
                                "enter",
                                four.rival.getClan(),
                                four.hero.getClan().getId(),
                                "Allies",
                                0)));
        events.put(
                "a clan leaves an alliance",
                new Event(
                        four -> {
                            ally(clanOf(four.hero), four.hero.getClan());
                            ally(clanOf(four.rival), four.hero.getClan());
                        },
                        four -> ReflectionTestUtils.invokeMethod(Alliances.class, "exit", four.rival.getClan())));
        events.put(
                "a duel is over",
                new Event(
                        four -> DuelManager.getInstance().addDuel(four.hero, four.rival, 0),
                        four -> DuelManager.getInstance().doSurrender(four.rival)));
        events.put(
                "a match of the olympiad begins",
                new Event(
                        four -> List.of(four.hero, four.rival).forEach(player -> {
                            OlympiadMatches.enterArena(player, OLYMPIAD_GAME, 0, 0);
                        }),
                        RelationScenes::beginTheMatch));
        events.put(
                "two teams of an event meet",
                new Event(
                        _ -> {},
                        four -> four.all().forEach(player -> {
                            EventPlayers.enter(player);
                            Teams.set(player, player == four.hero || player == four.mate ? Team.BLUE : Team.RED);
                            // As the events do it: everybody comes to the arena after that.
                            player.teleToLocation(player.getLocation(), false);
                            player.onTeleported();
                        })));
        events.put("a player gets the PvP flag", new Event(_ -> {}, four -> PvpFlag.set(four.rival, 1)));
        events.put("a player gets karma", new Event(_ -> {}, four -> Karma.set(four.rival, 100)));
        events.put(
                "two players enter a PvP zone",
                new Event(
                        _ -> {},
                        four -> List.of(four.hero, four.rival)
                                .forEach(player -> player.setInsideZone(ZoneId.PVP, true))));

        final Map<String, Consumer<RecordedFight>> scenes = new LinkedHashMap<>();
        events.forEach((name, event) -> scenes.put(name, fight -> play(fight, event)));
        scenes.put("a big clan is dissolved", RelationScenes::dissolveABigClan);
        return scenes;
    }

    private static void play(RecordedFight fight, Event event) {
        final Four[] four = new Four[1];
        fight.act(() -> four[0] = new Four(
                fight.player("hero", PlayerClass.WARRIOR, 1),
                fight.player("mate", PlayerClass.WARRIOR, 40),
                fight.player("rival", PlayerClass.WARRIOR, 80),
                fight.player("stranger", PlayerClass.WARRIOR, 120)));
        fight.play(Duration.ofMillis(300));
        fight.act(() -> event.before.accept(four[0]));
        // A duel is counted down first.
        fight.play(Duration.ofSeconds(10));
        // Everybody knows how it is, whether the game has told them or not.
        fight.act(() -> World.getPlayers().forEach(RelationUpdates::tellChanged));
        final List<String> before = new ArrayList<>();
        fight.act(() -> before.addAll(KnownRelations.answers()));

        fight.act(() -> event.happens.accept(four[0]));
        fight.play(Duration.ofSeconds(10));

        fight.require(
                "somebody is something else to somebody now",
                () -> !KnownRelations.answers().equals(before));
    }

    /** Most of all at once: to each of the others, and to a stranger, everybody is of no clan any more. */
    private static void dissolveABigClan(RecordedFight fight) {
        final List<Player> members = new ArrayList<>();
        fight.act(() -> {
            for (int i = 0; i < BIG_CLAN; i++) {
                members.add(fight.player("member" + i, PlayerClass.WARRIOR, 1 + i));
            }
            fight.player("stranger", PlayerClass.WARRIOR, 100);
            final Clan clan = clanOf(members.getFirst());
            members.stream().skip(1).forEach(member -> clan.addClanMember(member, 0));
        });
        fight.play(Duration.ofSeconds(3));
        fight.act(() -> World.getPlayers().forEach(RelationUpdates::tellChanged));

        fight.act(() -> {
            // As ClanDissolution does, but for what the clan owns and its row.
            final Clan clan = members.getFirst().getClan();
            final List<ClanMember> all = List.copyOf(clan.getMembers());
            all.forEach(clan::forgetMember);
            all.forEach(member -> MassWork.run(Kind.CROWD, () -> clan.takeFrom(member, 0)));
        });
        fight.play(Duration.ofSeconds(10));

        fight.require("nobody has a clan", () -> members.stream().allMatch(member -> member.getClan() == null));
    }

    // The stadium shows everybody inside anew, but it needs a match with nobles from the database.
    private static void beginTheMatch(Four four) {
        List.of(four.hero, four.rival).forEach(player -> OlympiadMatches.begin(player));
        final OlympiadGameTask match = mock(OlympiadGameTask.class);
        when(match.isBattleStarted()).thenReturn(true);
        final OlympiadStadiumZone stadium = mock(OlympiadStadiumZone.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(stadium, "olympiadTask", match);
        doReturn(four.hero.getInstanceId()).when(stadium).getInstanceId();
        doAnswer(call -> {
                    call.<List<Creature>>getArgument(0).addAll(four.all());
                    return null;
                })
                .when(stadium)
                .collectCharactersInside(any());
        stadium.updateZoneStatusForCharactersInside();
    }

    private static void party(Player leader, Player... others) {
        final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
        leader.setParty(party);
        for (Player other : others) {
            other.joinParty(party);
        }
    }

    // Who has the flag is attacked by a click, but not by its own channel.
    private static void twoPartiesWithAFlag(Four four) {
        party(four.hero, four.mate);
        party(four.rival, four.stranger);
        PvpFlag.set(four.rival, 1);
    }

    private static Clan clanOf(Player leader) {
        final Clan clan = new Clan(leader.getObjectId(), EntityIds.next(), "Clan of " + leader.getName());
        clan.addClanMember(leader, 0);
        clan.setLeader(clan.getClanMember(leader.getObjectId()));
        return clan;
    }

    private static void joins(Player player, Clan clan, int subunit) {
        ReflectionTestUtils.invokeMethod(
                ClassUtils.resolveClassName("app.l2nx.highfive.clan.command.AnswerClanInvitationHandler", null),
                "join",
                player,
                clan,
                subunit);
    }

    private static void war(Clan clan, Clan enemy) {
        clan.setEnemyClan(enemy);
        enemy.setEnemyClan(clan);
    }

    private static void ally(Clan clan, Clan leading) {
        clan.setAllyId(leading.getId());
        clan.setAllyName("Allies");
    }
}
