/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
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

    @Test
    void shortcuts_shouldAllBeOfThePlayer() {
        assertThat(frame(new ShortcutsShown(List.of(ITEM, SKILL, ACTION))))
                .isEqualTo("45" + "03000000"
                        + "01000000" + "01000000" + "07000000" + "01000000" + "08000000" + "00".repeat(12)
                        + "02000000" + "0d000000" + "03000000" + "66000000" + "00" + "01000000"
                        + "03000000" + "02000000" + "05000000" + "01000000");
    }

    @Test
    void shortcut_shouldTellWhomItActsFor() {
        assertThat(frame(new ShortcutShown(SKILL)))
                .isEqualTo("44" + "02000000" + "0d000000" + "03000000" + "66000000" + "00" + "02000000");
    }

    @Test
    void shortcut_shouldTellAnItemWithoutAReuseGroup() {
        assertThat(frame(new ShortcutShown(ITEM.toBuilder().reuseGroup(null).build())))
                .isEqualTo("44" + "01000000" + "01000000" + "07000000" + "01000000" + "ffffffff" + "00".repeat(12));
    }

    @Test
    void skills_shouldKeepTheEnchantInTheLevel() {
        assertThat(frame(SKILLS))
                .isEqualTo("5f" + "02000000"
                        + "00000000" + "66000000" + "03000000" + "00" + "01"
                        + "01000000" + "02000000" + "04000000" + "01" + "00");
    }

    private static String frame(ViewEvent event) {
        final ByteBuf frame = new P267Mappers(List.of(), List.of(new ShortcutMappers(), new SkillMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
