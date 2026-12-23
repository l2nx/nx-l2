/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.reflection.view.ReentryLocksShown;
import app.l2nx.protocol.game.p557.wire.SExInzoneWaitingInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ReflectionMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(
                ReentryLocksShown.class,
                event -> new SExInzoneWaitingInfo(
                        event.openWindow(),
                        event.currentTemplateId() == null ? SExInzoneWaitingInfo.NONE : event.currentTemplateId(),
                        event.locks().stream()
                                .map(lock -> new SExInzoneWaitingInfo.Lock(
                                        lock.templateId(),
                                        Math.toIntExact(lock.left().toSeconds())))
                                .toList())));
    }
}
