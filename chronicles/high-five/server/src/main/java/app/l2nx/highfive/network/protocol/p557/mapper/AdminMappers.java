/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class AdminMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        // The packet that draws lines is not known for this client.
        return List.of(shared(ZoneBordersShown.class, _ -> null));
    }
}
