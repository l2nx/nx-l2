/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.wire.SSsqInfo;
import app.l2nx.highfive.sevensigns.view.SevenSignsSkyShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SevenSignsMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(
                SevenSignsSkyShown.class,
                event -> new SSsqInfo(
                        switch (event.sky()) {
                            case NORMAL -> 0x100;
                            case DUSK -> 0x101;
                            case DAWN -> 0x102;
                        })));
    }
}
