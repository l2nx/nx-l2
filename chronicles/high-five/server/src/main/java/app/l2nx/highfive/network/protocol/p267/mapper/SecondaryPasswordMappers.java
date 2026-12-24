/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.login.view.SecondaryPasswordAsked;
import app.l2nx.highfive.login.view.SecondaryPasswordChecked;
import app.l2nx.highfive.login.view.SecondaryPasswordSet;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordAck;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordCheck;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ex2ndPasswordVerify;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SecondaryPasswordMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(SecondaryPasswordAsked.class, Ex2ndPasswordCheck::new),
                shared(SecondaryPasswordChecked.class, Ex2ndPasswordVerify::new),
                shared(SecondaryPasswordSet.class, Ex2ndPasswordAck::new));
    }
}
