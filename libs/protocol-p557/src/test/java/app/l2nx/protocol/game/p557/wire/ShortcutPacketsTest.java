/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The lengths and the constant fields are those a real 557 client confirms. */
class ShortcutPacketsTest {
    private static final Shortcut ITEM = Shortcut.builder()
            .kind(Shortcut.Kind.ITEM)
            .position(1)
            .id(7)
            .reuseGroup(8)
            .build();
    private static final Shortcut SKILL = Shortcut.builder()
            .kind(Shortcut.Kind.SKILL)
            .position(13)
            .id(3)
            .level(37)
            .subLevel(1002)
            .reuseGroup(Shortcut.NO_REUSE_GROUP)
            .build();
    private static final Shortcut ACTION = Shortcut.builder()
            .kind(Shortcut.Kind.ACTION)
            .position(2)
            .id(5)
            .ofSummon(true)
            .build();

    private static final String ITEM_HEX =
            "01000000" + "01000000" + "00" + "07000000" + "01000000" + "08000000" + "00".repeat(24);
    private static final String SKILL_HEX =
            "02000000" + "0d000000" + "00" + "03000000" + "2500" + "ea03" + "ffffffff" + "00" + "01000000";

    @Test
    void init_shouldListEveryShortcutByItsKind() {
        assertThat(hex(new SShortcutInit(List.of(ITEM, SKILL, ACTION))))
                .isEqualTo("45" + "03000000" + ITEM_HEX + SKILL_HEX + "03000000" + "02000000" + "00" + "05000000"
                        + "02000000");
    }

    @Test
    void register_shouldHaveTheLengthsAClientConfirms() {
        assertThat(hex(new SShortcutRegister(ITEM))).isEqualTo("44" + ITEM_HEX).hasSize(2 * 46);
        assertThat(hex(new SShortcutRegister(SKILL)))
                .isEqualTo("44" + SKILL_HEX + "00".repeat(8))
                .hasSize(2 * 35);
    }

    @Test
    void skillList_shouldTellTheEnchantBesideTheLevel() {
        assertThat(hex(new SSkillList(List.of(SSkillList.Entry.builder()
                        .id(3)
                        .level(37)
                        .subLevel(1002)
                        .passive(true)
                        .enchantable(true)
                        .build()))))
                .isEqualTo("5f" + "01000000" + "01000000" + "2500" + "ea03" + "03000000" + "ffffffff" + "00" + "01"
                        + "00000000");
    }

    @Test
    void clientPackets_shouldReadWhatTheClientSends() {
        final CShortcutReg register = CShortcutReg.builder()
                .kind(2)
                .position(13)
                .id(3)
                .level(37)
                .subLevel(1002)
                .characterType(1)
                .build();

        assertThat(hex(register)).hasSize(2 * 30);
        assertThat(CShortcutReg.decode(written(register).skipBytes(1))).isEqualTo(register);
        assertThat(hex(new CDelShortcut(13))).isEqualTo("3f0d000000");
        assertThat(CDelShortcut.decode(written(new CDelShortcut(13)).skipBytes(1)))
                .isEqualTo(new CDelShortcut(13));
    }

    @Test
    void macros_shouldBeTheSameInBothDirections() {
        final Macro macro = Macro.builder()
                .id(1_000)
                .name("A")
                .description("B")
                .acronym("C")
                .icon(5)
                .steps(List.of(new Macro.Step(3, 7, 2, "D")))
                .build();
        final String expected = "e8030000" + "41000000" + "42000000" + "43000000" + "05000000" + "01" + "01" + "03"
                + "07000000" + "02" + "44000000";

        assertThat(hex(new CMakeMacro(macro))).isEqualTo("cd" + expected);
        assertThat(CMakeMacro.decode(written(new CMakeMacro(macro)).skipBytes(1)))
                .isEqualTo(new CMakeMacro(macro));
        assertThat(hex(new SMacroList.Entry(2, macro))).isEqualTo("e8" + "01" + "00000000" + "02" + "01" + expected);
        assertThat(hex(new SMacroList.Entry(0, null))).isEqualTo("e8" + "01" + "00000000" + "00" + "00");
        assertThat(hex(new SMacroList.Deleted(1_000))).isEqualTo("e8" + "00" + "e8030000" + "00" + "01");
        assertThat(CDeleteMacro.decode(written(new CDeleteMacro(1_000)).skipBytes(1)))
                .isEqualTo(new CDeleteMacro(1_000));
    }

    private static String hex(WirePacket packet) {
        return ByteBufUtil.hexDump(written(packet));
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
