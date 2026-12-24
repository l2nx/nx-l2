/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.henna.view.DrawnHennasShown;
import app.l2nx.highfive.henna.view.HennaOffersShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown.BaseStats;
import app.l2nx.highfive.henna.view.HennaPrice;
import app.l2nx.highfive.henna.view.HennasInspected;
import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SGmHennaInfo;
import app.l2nx.protocol.game.p557.wire.SHennaInfo;
import app.l2nx.protocol.game.p557.wire.SHennaList;
import app.l2nx.protocol.game.p557.wire.SHennaPreview;
import app.l2nx.protocol.game.p557.wire.SHennaPreview.Stat;
import java.util.List;
import java.util.function.ToLongFunction;
import org.springframework.stereotype.Component;

@Component
final class HennaMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(HennasInspected.class, event -> new SGmHennaInfo(hennas(event.hennas()))),
                shared(HennasShown.class, HennaMappers::hennas),
                shared(
                        HennaOffersShown.class,
                        event -> new SHennaList(false, event.adena(), rows(event.offers(), HennaPrice::dyesHeld))),
                shared(
                        DrawnHennasShown.class,
                        event -> new SHennaList(true, event.adena(), rows(event.drawn(), HennaPrice::dyes))),
                shared(HennaPreviewShown.class, HennaMappers::preview));
    }

    private static SHennaInfo hennas(HennasShown event) {
        return SHennaInfo.builder()
                .intel(event.intel())
                .str(event.str())
                .con(event.con())
                .men(event.men())
                .dex(event.dex())
                .wit(event.wit())
                .dyes(event.dyes())
                .build();
    }

    private static List<SHennaList.Row> rows(List<HennaPrice> prices, ToLongFunction<HennaPrice> dyes) {
        return prices.stream()
                .map(price -> SHennaList.Row.builder()
                        .hennaId(price.hennaId())
                        .dyeTemplateId(price.dyeTemplateId())
                        .dyes(dyes.applyAsLong(price))
                        .fee(price.fee())
                        .allowed(price.allowed())
                        .build())
                .toList();
    }

    private static SHennaPreview preview(HennaPreviewShown event) {
        final HennaPrice price = event.price();
        final BaseStats now = event.now();
        final BaseStats then = event.then();
        return SHennaPreview.builder()
                .erased(event.erased())
                .hennaId(price.hennaId())
                .dyeTemplateId(price.dyeTemplateId())
                .dyes(event.erased() ? price.dyes() : price.dyesHeld())
                .fee(price.fee())
                .allowed(price.allowed())
                .adena(event.adena())
                .intel(new Stat(now.intel(), then.intel()))
                .str(new Stat(now.str(), then.str()))
                .con(new Stat(now.con(), then.con()))
                .men(new Stat(now.men(), then.men()))
                .dex(new Stat(now.dex(), then.dex()))
                .wit(new Stat(now.wit(), then.wit()))
                .build();
    }
}
