/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SNewCharacterSuccess;
import org.springframework.stereotype.Component;

@Component
public final class StartingClassesShownMapper implements OutboundMapper<StartingClassesShown> {
    @Override
    public Class<StartingClassesShown> eventType() {
        return StartingClassesShown.class;
    }

    @Override
    public Object map(StartingClassesShown event, GameClient viewer) {
        return new SNewCharacterSuccess(event.classes().stream()
                .map(start -> SNewCharacterSuccess.Template.builder()
                        .race(start.race().ordinal())
                        .classId(start.classId())
                        .strength(start.strength())
                        .dexterity(start.dexterity())
                        .constitution(start.constitution())
                        .intelligence(start.intelligence())
                        .wit(start.wit())
                        .mentality(start.mentality())
                        .build())
                .toList());
    }

    @Override
    public int sizeHint() {
        return 1024;
    }
}
