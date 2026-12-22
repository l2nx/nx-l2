/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.character.view.StatusIconsShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SEtcStatusUpdate;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwnStatusMappingTest {
    private record Vitals(double hp, int maxHp, double mp, int maxMp, double cp, int maxCp) implements VitalsView {
        @Override
        public boolean looksDead() {
            return false;
        }

        @Override
        public double hpShare() {
            throw new AssertionError("the own client gets the numbers");
        }

        @Override
        public double cpShare() {
            throw new AssertionError("the own client gets the numbers");
        }
    }

    private static final OwnVitalsShown VITALS = new OwnVitalsShown(7, new Vitals(150.7, 300, 20.9, 40, 5.5, 60));
    private static final StatusIconsShown ICONS = StatusIconsShown.builder()
            .charges(1)
            .weightPenalty(2)
            .weaponPenalty(3)
            .armorPenalty(4)
            .deathPenalty(5)
            .souls(6)
            .chatBlocked(true)
            .charmOfCourage(true)
            .build();

    @Test
    void ownVitals_shouldBeTheSixPointsCutToWholeNumbers() {
        assertThat(Rows.packet(new CharacterMappers().rows(), VITALS))
                .isEqualTo(SStatusUpdate.builder()
                        .objectId(7)
                        .attributes(List.of(
                                new Attribute(SStatusUpdate.MAX_HP, 300),
                                new Attribute(SStatusUpdate.CUR_HP, 150),
                                new Attribute(SStatusUpdate.MAX_MP, 40),
                                new Attribute(SStatusUpdate.CUR_MP, 20),
                                new Attribute(SStatusUpdate.MAX_CP, 60),
                                new Attribute(SStatusUpdate.CUR_CP, 5)))
                        .build());
    }

    @Test
    void statusIcons_shouldBeThePenaltiesOfTheClient() {
        assertThat(Rows.packet(new CharacterMappers().rows(), ICONS))
                .isEqualTo(SEtcStatusUpdate.builder()
                        .charges(1)
                        .weightPenalty(2)
                        .weaponPenalty(3)
                        .armorPenalty(4)
                        .deathPenalty(5)
                        .souls(6)
                        .chatBlocked(true)
                        .charmOfCourage(true)
                        .build());
    }
}
