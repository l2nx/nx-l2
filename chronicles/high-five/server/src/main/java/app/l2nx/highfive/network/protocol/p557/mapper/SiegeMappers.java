/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.DefenderStandings;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.residence.view.ClanHallDecorationShown;
import app.l2nx.highfive.siege.view.FortressSiegeShown;
import app.l2nx.highfive.siege.view.SiegeAttackersShown;
import app.l2nx.highfive.siege.view.SiegeClanView;
import app.l2nx.highfive.siege.view.SiegeDefendersShown;
import app.l2nx.highfive.siege.view.SiegeShown;
import app.l2nx.protocol.game.p557.wire.SAgitDecoInfo;
import app.l2nx.protocol.game.p557.wire.SCastleSiegeClanList;
import app.l2nx.protocol.game.p557.wire.SCastleSiegeInfo;
import app.l2nx.protocol.game.p557.wire.SExShowFortressSiegeInfo;
import app.l2nx.protocol.game.p557.wire.SiegeClan;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** No real client confirms these packets. */
@Component
final class SiegeMappers implements P557Table {
    private static final int NO_CRYSTAL = 0;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(SiegeShown.class, SiegeMappers::siege),
                shared(
                        SiegeAttackersShown.class,
                        event -> new SCastleSiegeClanList(
                                SCastleSiegeClanList.ATTACKERS,
                                event.residenceId(),
                                event.clans().stream()
                                        .map(clan -> clan(clan, null))
                                        .toList())),
                shared(
                        SiegeDefendersShown.class,
                        event -> new SCastleSiegeClanList(
                                SCastleSiegeClanList.DEFENDERS,
                                event.castleId(),
                                event.clans().stream()
                                        .map(clan -> clan(clan.clan(), DefenderStandings.of(clan.standing())))
                                        .toList())),
                shared(
                        FortressSiegeShown.class,
                        event -> new SExShowFortressSiegeInfo(event.fortressId(), event.barracks(), event.taken())),
                shared(ClanHallDecorationShown.class, SiegeMappers::decoration));
    }

    private static SCastleSiegeInfo siege(SiegeShown event) {
        final SCastleSiegeInfo.SCastleSiegeInfoBuilder window = SCastleSiegeInfo.builder()
                .residenceId(event.residenceId())
                .lord(event.lord())
                .now(seconds(event.now()))
                .date(event.date() == null ? 0 : seconds(event.date()))
                .choices(event.choices().stream().map(SiegeMappers::seconds).toList());
        final SiegeClanView owner = event.owner();
        if (owner != null) {
            window.ownerId(owner.clanId())
                    .ownerName(owner.name())
                    .ownerLeader(owner.leader())
                    .allianceId(owner.allianceId())
                    .allianceName(owner.allianceName());
        }
        return window.build();
    }

    private static SiegeClan clan(SiegeClanView clan, Integer standing) {
        return SiegeClan.builder()
                .clanId(clan.clanId())
                .name(clan.name())
                .leader(clan.leader())
                .crestId(clan.crestId())
                .standing(standing)
                .allianceId(clan.allianceId())
                .allianceName(clan.allianceName())
                .allianceCrestId(clan.allianceCrestId())
                .build();
    }

    /** Fireplace, carpet, statue, chandelier, mirror, crystal, curtains, magic curtain, two flags, platform, items. */
    private static SAgitDecoInfo decoration(ClanHallDecorationShown event) {
        return new SAgitDecoInfo(
                event.clanHallId(),
                List.of(
                        event.hp(),
                        event.mp(),
                        event.mp(),
                        event.exp(),
                        event.teleport(),
                        NO_CRYSTAL,
                        event.curtains(),
                        event.items(),
                        event.support(),
                        event.support(),
                        event.platform(),
                        event.items()));
    }

    private static int seconds(Instant time) {
        return (int) time.getEpochSecond();
    }
}
