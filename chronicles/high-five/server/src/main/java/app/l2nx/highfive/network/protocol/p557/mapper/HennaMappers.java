/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SHennaInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class HennaMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(
                HennasShown.class,
                event -> SHennaInfo.builder()
                        .intel(event.intel())
                        .str(event.str())
                        .con(event.con())
                        .men(event.men())
                        .dex(event.dex())
                        .wit(event.wit())
                        .dyes(event.dyes())
                        .build()));
    }
}
