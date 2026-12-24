/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.login.view.SecondaryPasswordAsked;
import app.l2nx.highfive.login.view.SecondaryPasswordChecked;
import app.l2nx.highfive.login.view.SecondaryPasswordSet;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SEx2ndPasswordAck;
import app.l2nx.protocol.game.p557.wire.SEx2ndPasswordCheck;
import app.l2nx.protocol.game.p557.wire.SEx2ndPasswordVerify;
import java.util.List;
import org.springframework.stereotype.Component;

/** No real client confirms these packets. */
@Component
final class SecondaryPasswordMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        SecondaryPasswordAsked.class,
                        event -> new SEx2ndPasswordCheck(event.need().ordinal())),
                shared(
                        SecondaryPasswordChecked.class,
                        event -> new SEx2ndPasswordVerify(event.result().ordinal(), event.attempts())),
                shared(SecondaryPasswordSet.class, event -> new SEx2ndPasswordAck(event.accepted())));
    }
}
