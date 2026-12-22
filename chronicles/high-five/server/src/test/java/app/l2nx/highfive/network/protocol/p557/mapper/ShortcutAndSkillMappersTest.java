/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import app.l2nx.protocol.game.p557.wire.SShortcutInit;
import app.l2nx.protocol.game.p557.wire.SShortcutRegister;
import app.l2nx.protocol.game.p557.wire.SSkillList;
import app.l2nx.protocol.game.p557.wire.Shortcut;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShortcutAndSkillMappersTest {
    private static final ShownShortcut ITEM = ShownShortcut.builder()
            .position(1)
            .type(ShortcutType.ITEM)
            .id(7)
            .reuseGroup(8)
            .build();
    private static final ShownShortcut SKILL = ShownShortcut.builder()
            .position(13)
            .type(ShortcutType.SKILL)
            .id(3)
            .level(102)
            .ofSummon(true)
            .build();
    private static final ShownShortcut ACTION =
            ShownShortcut.builder().position(2).type(ShortcutType.ACTION).id(5).build();
    private static final SkillsShown SKILLS = new SkillsShown(List.of(
            ShownSkill.builder().id(3).level(102).enchantable(true).build(),
            ShownSkill.builder().id(4).level(2).passive(true).disabled(true).build()));

    private final SkillData skills = mock(SkillData.class);

    @BeforeEach
    void setUp() {
        when(skills.getMaxLevel(3)).thenReturn(37);
    }

    @Test
    void shortcuts_shouldKeepTheirOrder() {
        assertThat(Rows.packet(new ShortcutMappers(skills).rows(), new ShortcutsShown(List.of(ITEM, ACTION))))
                .isEqualTo(new SShortcutInit(List.of(
                        Shortcut.builder()
                                .kind(Shortcut.Kind.ITEM)
                                .position(1)
                                .id(7)
                                .reuseGroup(8)
                                .build(),
                        Shortcut.builder()
                                .kind(Shortcut.Kind.ACTION)
                                .position(2)
                                .id(5)
                                .reuseGroup(-1)
                                .build())));
    }

    @Test
    void shortcut_shouldSplitAnEnchantedSkillIntoItsLastLevelAndTheEnchant() {
        assertThat(Rows.packet(new ShortcutMappers(skills).rows(), new ShortcutShown(SKILL)))
                .isEqualTo(new SShortcutRegister(Shortcut.builder()
                        .kind(Shortcut.Kind.SKILL)
                        .position(13)
                        .id(3)
                        .level(37)
                        .subLevel(1002)
                        .reuseGroup(-1)
                        .ofSummon(true)
                        .build()));
    }

    @Test
    void skills_shouldSplitAnEnchantedSkillIntoItsLastLevelAndTheEnchant() {
        assertThat(Rows.packet(new SkillMappers(skills).rows(), SKILLS))
                .isEqualTo(new SSkillList(List.of(
                        SSkillList.Entry.builder()
                                .id(3)
                                .level(37)
                                .subLevel(1002)
                                .enchantable(true)
                                .build(),
                        SSkillList.Entry.builder()
                                .id(4)
                                .level(2)
                                .passive(true)
                                .disabled(true)
                                .build())));
    }
}
