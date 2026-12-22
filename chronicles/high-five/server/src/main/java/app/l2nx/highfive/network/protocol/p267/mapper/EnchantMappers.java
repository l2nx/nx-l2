/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.EnchantResult;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class EnchantMappers implements P267Table {
    private static final int CANCELLED = 2;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(ScrollEnchantCancelled.class, _ -> new EnchantResult(CANCELLED, 0, 0)));
    }
}
