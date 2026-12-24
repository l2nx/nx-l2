/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.SevenSignsNumbers;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.raidboss.view.RaidPointsShown;
import app.l2nx.highfive.sevensigns.SealRule;
import app.l2nx.highfive.sevensigns.view.FestivalsShown;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Best;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import app.l2nx.highfive.sevensigns.view.SealVotesShown;
import app.l2nx.highfive.sevensigns.view.SevenSignsPage;
import app.l2nx.highfive.sevensigns.view.StandingsShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown.Standing;
import app.l2nx.protocol.game.p557.wire.SExGetBossRecord;
import app.l2nx.protocol.game.p557.wire.SSsqStatus;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The windows of the Seven Signs and of the points for raids. Fields as in {@code p267}; no real client confirms these
 * packets.
 */
@Component
final class RecordMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(StandingsShown.class, RecordMappers::standings),
                shared(FestivalsShown.class, RecordMappers::festivals),
                shared(SealVotesShown.class, RecordMappers::votes),
                shared(SealForecastShown.class, RecordMappers::forecast),
                shared(
                        RaidPointsShown.class,
                        event -> new SExGetBossRecord(
                                event.rank(),
                                event.total(),
                                event.bosses().stream()
                                        .map(boss -> new SExGetBossRecord.Boss(boss.npcId(), boss.points()))
                                        .toList())));
    }

    private static SSsqStatus page(SevenSignsPage event, SSsqStatus.Page page) {
        return new SSsqStatus(event.period().ordinal(), page);
    }

    private static SSsqStatus standings(StandingsShown event) {
        return page(
                event,
                SSsqStatus.Standings.builder()
                        .cycle(event.cycle())
                        .periodMessage(SevenSignsNumbers.of(event.period()))
                        .endMessage(SevenSignsNumbers.endOf(event.period()))
                        .side(event.side().ordinal())
                        .seal(event.seal())
                        .stones(event.stones())
                        .ancientAdena(event.ancientAdena())
                        .dusk(standing(event.dusk()))
                        .dawn(standing(event.dawn()))
                        .build());
    }

    private static SSsqStatus.Standing standing(Standing standing) {
        return new SSsqStatus.Standing(standing.stones(), standing.festivals(), standing.total(), standing.percent());
    }

    private static SSsqStatus festivals(FestivalsShown event) {
        return page(
                event,
                new SSsqStatus.Festivals(event.festivals().stream()
                        .map(festival ->
                                new SSsqStatus.Festival(festival.worth(), best(festival.dusk()), best(festival.dawn())))
                        .toList()));
    }

    private static SSsqStatus.Best best(Best best) {
        return new SSsqStatus.Best(best.score(), best.party());
    }

    private static SSsqStatus votes(SealVotesShown event) {
        return page(
                event,
                new SSsqStatus.Seals(
                        SealRule.PERCENT_TO_KEEP,
                        SealRule.PERCENT_TO_TAKE,
                        event.seals().stream()
                                .map(seal -> new SSsqStatus.Seal(
                                        seal.number(), seal.owner().ordinal(), seal.duskPercent(), seal.dawnPercent()))
                                .toList()));
    }

    private static SSsqStatus forecast(SealForecastShown event) {
        return page(
                event,
                new SSsqStatus.Forecast(
                        event.winner().ordinal(),
                        event.seals().stream()
                                .map(seal -> new SSsqStatus.SealForecast(
                                        seal.number(), seal.owner().ordinal(), SevenSignsNumbers.of(seal.reason())))
                                .toList()));
    }
}
