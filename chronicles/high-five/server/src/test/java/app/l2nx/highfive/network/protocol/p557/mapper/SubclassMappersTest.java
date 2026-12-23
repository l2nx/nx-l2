/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.subclass.view.ClassesShown;
import app.l2nx.highfive.subclass.view.ClassesShown.ShownClass;
import app.l2nx.protocol.game.p557.wire.SExSubjobInfo;
import app.l2nx.protocol.game.p557.wire.SExSubjobInfo.Kind;
import app.l2nx.protocol.game.p557.wire.SExSubjobInfo.Subjob;
import java.util.List;
import org.junit.jupiter.api.Test;

class SubclassMappersTest {
    @Test
    void classes_shouldTellTheBaseClassFromTheSubclasses() {
        final ClassesShown event = new ClassesShown(
                PlayerClass.PALADIN,
                Race.HUMAN,
                List.of(new ShownClass(0, PlayerClass.DUELIST, 76), new ShownClass(1, PlayerClass.PALADIN, 40)));

        assertThat(Rows.packet(new SubclassMappers().rows(), event))
                .isEqualTo(new SExSubjobInfo(
                        5, 0, List.of(new Subjob(0, 88, 76, Kind.BASE), new Subjob(1, 5, 40, Kind.SUBCLASS))));
    }
}
