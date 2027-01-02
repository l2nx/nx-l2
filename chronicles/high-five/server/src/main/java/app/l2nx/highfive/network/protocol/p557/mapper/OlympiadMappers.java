/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.mechanics.olympiad.OlympiadInfo;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.olympiad.view.HeroesShown;
import app.l2nx.highfive.olympiad.view.OlympiadBattleLeft;
import app.l2nx.highfive.olympiad.view.OlympiadMatchDecided;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged;
import app.l2nx.highfive.olympiad.view.OlympiadParticipantShown;
import app.l2nx.highfive.teleport.view.ObservationEnded;
import app.l2nx.highfive.teleport.view.ObservationStarted;
import app.l2nx.protocol.game.p557.wire.SExHeroList;
import app.l2nx.protocol.game.p557.wire.SExOlympiadMatchEnd;
import app.l2nx.protocol.game.p557.wire.SExOlympiadMatchList;
import app.l2nx.protocol.game.p557.wire.SExOlympiadMatchResult;
import app.l2nx.protocol.game.p557.wire.SExOlympiadMatchResult.Team;
import app.l2nx.protocol.game.p557.wire.SExOlympiadMode;
import app.l2nx.protocol.game.p557.wire.SExOlympiadUserInfo;
import app.l2nx.protocol.game.p557.wire.SObserverEnd;
import app.l2nx.protocol.game.p557.wire.SObserverStart;
import java.util.List;
import org.springframework.stereotype.Component;

/** Fields as in {@code p267}; no real client confirms these packets. */
@Component
final class OlympiadMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(OlympiadMatchesShown.class, OlympiadMappers::matches),
                shared(OlympiadMatchDecided.class, OlympiadMappers::result),
                shared(OlympiadParticipantShown.class, OlympiadMappers::participant),
                shared(OlympiadBattleLeft.class, _ -> new SExOlympiadMatchEnd()),
                shared(OlympiadModeChanged.class, OlympiadMappers::mode),
                shared(HeroesShown.class, OlympiadMappers::heroes),
                shared(ObservationStarted.class, event -> new SObserverStart(event.x(), event.y(), event.z())),
                shared(ObservationEnded.class, event -> new SObserverEnd(event.x(), event.y(), event.z())));
    }

    private static SExOlympiadMode mode(OlympiadModeChanged event) {
        return new SExOlympiadMode(
                switch (event.mode()) {
                    case OUTSIDE -> 0;
                    case FIGHTS -> 2;
                    case WATCHES -> 3;
                });
    }

    private static SExOlympiadUserInfo participant(OlympiadParticipantShown event) {
        return SExOlympiadUserInfo.builder()
                .side(event.side())
                .objectId(event.handle())
                .name(event.name())
                .classId(event.classId())
                .hp(event.hp())
                .maxHp(event.maxHp())
                .cp(event.cp())
                .maxCp(event.maxCp())
                .build();
    }

    private static SExOlympiadMatchList matches(OlympiadMatchesShown event) {
        return new SExOlympiadMatchList(event.matches().stream()
                .map(match -> SExOlympiadMatchList.Match.builder()
                        .stadium(match.stadium())
                        .type(
                                switch (match.type()) {
                                    case NON_CLASSED -> 1;
                                    case CLASSED -> 2;
                                    case TEAMS -> -1;
                                    case OTHER -> 0;
                                })
                        .state(match.fighting() ? 2 : 1)
                        .first(match.first())
                        .second(match.second())
                        .build())
                .toList());
    }

    private static SExOlympiadMatchResult result(OlympiadMatchDecided event) {
        return new SExOlympiadMatchResult(
                event.tie(), team(event.winnerSide(), event.winners()), team(event.loserSide(), event.losers()));
    }

    private static Team team(int side, List<OlympiadInfo> members) {
        return new Team(
                side,
                members.stream()
                        .map(member -> SExOlympiadMatchResult.Member.builder()
                                .name(member.name())
                                .clanName(member.clanName())
                                .clanId(member.clanId())
                                .classId(member.classId())
                                .damage(member.damage())
                                .points(member.currentPoints())
                                .pointsWon(member.diffPoints())
                                .build())
                        .toList());
    }

    private static SExHeroList heroes(HeroesShown event) {
        return new SExHeroList(
                ServerConfig.SERVER_ID,
                event.heroes().stream()
                        .map(hero -> SExHeroList.Hero.builder()
                                .name(hero.name())
                                .classId(hero.classId())
                                .clanName(hero.clan())
                                .clanCrestId(hero.clanCrest())
                                .allyName(hero.alliance())
                                .allyCrestId(hero.allianceCrest())
                                .times(hero.times())
                                .build())
                        .toList());
    }
}
