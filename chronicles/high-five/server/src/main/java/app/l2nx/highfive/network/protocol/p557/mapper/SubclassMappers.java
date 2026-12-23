/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.playerclass.PlayedClasses;
import app.l2nx.highfive.subclass.view.ClassesShown;
import app.l2nx.protocol.game.p557.wire.SExSubjobInfo;
import app.l2nx.protocol.game.p557.wire.SExSubjobInfo.Kind;
import app.l2nx.protocol.game.p557.wire.SExSubjobInfo.Subjob;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SubclassMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(
                ClassesShown.class,
                event -> new SExSubjobInfo(
                        event.inPlay().getId(),
                        event.race().ordinal(),
                        event.classes().stream()
                                .map(shown -> new Subjob(
                                        shown.index(),
                                        shown.playerClass().getId(),
                                        shown.level(),
                                        shown.index() == PlayedClasses.BASE_INDEX ? Kind.BASE : Kind.SUBCLASS))
                                .toList())));
    }
}
