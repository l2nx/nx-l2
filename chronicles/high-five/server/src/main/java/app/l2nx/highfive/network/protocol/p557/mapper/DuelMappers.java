/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.duel.view.DuelAsked;
import app.l2nx.highfive.duel.view.DuelEnded;
import app.l2nx.highfive.duel.view.DuelReady;
import app.l2nx.highfive.duel.view.DuelStarted;
import app.l2nx.highfive.duel.view.OpponentShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.wire.SExDuelAskStart;
import app.l2nx.protocol.game.p557.wire.SExDuelEnd;
import app.l2nx.protocol.game.p557.wire.SExDuelReady;
import app.l2nx.protocol.game.p557.wire.SExDuelStart;
import app.l2nx.protocol.game.p557.wire.SExDuelUpdateUserInfo;
import java.util.List;
import org.springframework.stereotype.Component;

/** No real client confirms these packets. */
@Component
final class DuelMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(DuelAsked.class, event -> new SExDuelAskStart(event.challenger(), event.party())),
                shared(DuelReady.class, event -> new SExDuelReady(event.party())),
                shared(DuelStarted.class, event -> new SExDuelStart(event.party())),
                shared(DuelEnded.class, event -> new SExDuelEnd(event.party())),
                shared(OpponentShown.class, DuelMappers::opponent));
    }

    private static SExDuelUpdateUserInfo opponent(OpponentShown event) {
        final VitalsView vitals = event.vitals();
        return SExDuelUpdateUserInfo.builder()
                .name(event.name())
                .objectId(event.handle())
                .classId(event.classId())
                .level(event.level())
                .hp((int) vitals.hp())
                .maxHp(vitals.maxHp())
                .mp((int) vitals.mp())
                .maxMp(vitals.maxMp())
                .cp((int) vitals.cp())
                .maxCp(vitals.maxCp())
                .build();
    }
}
