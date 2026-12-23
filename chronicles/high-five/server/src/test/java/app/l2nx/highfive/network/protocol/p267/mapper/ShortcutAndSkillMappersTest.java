/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillCanceled;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillLaunched;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SkillCoolTime;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.MacroShown;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.skill.view.AbnormalsShown;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.skill.view.CastStarted;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.skill.view.EffectIcon;
import app.l2nx.highfive.skill.view.HealingPotionShown;
import app.l2nx.highfive.skill.view.ParticipantAbnormalsShown;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p267.serverpackets.SMagicSkillUse;
import app.l2nx.protocol.game.p267.serverpackets.SMagicSkillUse.GroundLocation;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShortcutAndSkillMappersTest {
    private static final CooldownsShown COOLDOWNS = new CooldownsShown(List.of(
            CooldownsShown.Entry.builder()
                    .skillId(3)
                    .skillLevel(102)
                    .whole(Duration.ofSeconds(300))
                    .left(Duration.ofMillis(61_900))
                    .build(),
            CooldownsShown.Entry.builder()
                    .skillId(4)
                    .skillLevel(1)
                    .whole(Duration.ofSeconds(10))
                    .left(Duration.ofMillis(300))
                    .build()));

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
    void macros_shouldTellHowManyThereAre() {
        final Macro macro = Macro.builder()
                .id(1000)
                .icon(2)
                .name("A")
                .description("B")
                .acronym("C")
                .steps(List.of(Macro.Step.builder()
                        .type(MacroType.SKILL)
                        .first(3)
                        .second(4)
                        .text("D")
                        .build()))
                .build();

        assertThat(frame(MacroShown.builder().revision(7).count(5).macro(macro).build()))
                .isEqualTo("e8" + "07000000" + "00" + "05" + "01"
                        + "e8030000" + "41000000" + "42000000" + "43000000" + "02" + "01"
                        + "01" + "01" + "03000000" + "04" + "44000000");
        assertThat(frame(MacroShown.builder().revision(7).build())).isEqualTo("e8" + "07000000" + "00" + "00" + "00");
    }

    @Test
    void skills_shouldKeepTheEnchantInTheLevel() {
        assertThat(frame(SKILLS))
                .isEqualTo("5f" + "02000000"
                        + "00000000" + "66000000" + "03000000" + "00" + "01"
                        + "01000000" + "02000000" + "04000000" + "01" + "00");
    }

    /** Half a minute left, and one that does not run out. */
    @Test
    void abnormals_shouldTellTheTimeLeft() {
        final List<EffectIcon> icons = List.of(new EffectIcon(1_204, 2, 30), new EffectIcon(7, 101, null));
        final String expected = "b4040000" + "0200" + "1e000000" + "07000000" + "6500" + "ffffffff";

        assertThat(frame(new AbnormalsShown(icons))).isEqualTo("85" + "0200" + expected);
        assertThat(frame(new ParticipantAbnormalsShown(9, icons)))
                .isEqualTo("fe" + "7b00" + "09000000" + "02000000" + expected);
    }

    @Test
    void healingPotion_shouldLeaveItsPlaceEmpty_whenItWorksNoLonger() {
        assertThat(frame(new HealingPotionShown(new EffectIcon(2_037, 1, 15))))
                .isEqualTo("fa" + "f5070000" + "01000000" + "0f000000");
        assertThat(frame(new HealingPotionShown(null))).isEqualTo("fa" + "00".repeat(12));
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

    @Test
    void animation_shouldBeACastWithoutACooldown() {
        final PlaceView here = place(1, -2, 3);
        final PlaceView there = place(4, 5, -6);
        final SkillAnimationPlayed event = SkillAnimationPlayed.builder()
                .handle(7)
                .place(here)
                .targetHandle(8)
                .targetPlace(there)
                .skillId(2_039)
                .skillLevel(1)
                .time(Duration.ofMillis(1_500))
                .build();

        assertThat(Rows.packet(new SkillMappers().rows(), event))
                .isEqualTo(SMagicSkillUse.builder()
                        .objectId(7)
                        .targetObjectId(8)
                        .skillId(2_039)
                        .skillLevel(1)
                        .hitTime(1_500)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .groundLocations(List.of())
                        .targetX(4)
                        .targetY(5)
                        .targetZ(-6)
                        .build());
    }

    @Test
    void cooldowns_shouldBeToldInSeconds_neverZero() {
        final ByteBuf frame =
                new SkillCoolTime(COOLDOWNS).serialize(mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT);

        assertThat(ByteBufUtil.hexDump(frame))
                .endsWith("02000000" + "03000000660000002c0100003d000000" + "04000000010000000a00000001000000");
        frame.release();
    }

    @Test
    void cast_shouldNameItsTimeAndCooldown_andItsPointOnTheGround() {
        final SMagicSkillUse expected = SMagicSkillUse.builder()
                .objectId(7)
                .targetObjectId(8)
                .skillId(3)
                .skillLevel(102)
                .hitTime(1_500)
                .reuseDelay(6_000)
                .x(1)
                .y(-2)
                .z(3)
                .groundLocations(List.of())
                .targetX(4)
                .targetY(5)
                .targetZ(-6)
                .build();

        assertThat(Rows.packet(new SkillMappers().rows(), cast().build())).isEqualTo(expected);
        assertThat(Rows.packet(
                        new SkillMappers().rows(),
                        cast().point(new CastPoint(10, -11, 12)).build()))
                .isEqualTo(expected.toBuilder()
                        .groundLocations(List.of(new GroundLocation(10, -11, 12)))
                        .build());
    }

    @Test
    void launch_shouldNameEveryTarget() {
        assertThat(hex(new MagicSkillLaunched(new CastLaunched(7, 3, 102, IntImmutableList.of(8, 9)))))
                .endsWith("54" + "07000000" + "03000000" + "66000000" + "02000000" + "08000000" + "09000000");
    }

    @Test
    void cancel_shouldNameTheCaster() {
        assertThat(hex(new MagicSkillCanceled(new CastCancelled(7)))).endsWith("49" + "07000000");
    }

    private static String hex(ServerPacket packet) {
        final ByteBuf frame = packet.serialize(mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT);
        try {
            return ByteBufUtil.hexDump(frame);
        } finally {
            frame.release();
        }
    }

    private static CastStarted.CastStartedBuilder cast() {
        final PlaceView here = place(1, -2, 3);
        final PlaceView there = place(4, 5, -6);
        return CastStarted.builder()
                .handle(7)
                .place(here)
                .targetHandle(8)
                .targetPlace(there)
                .skillId(3)
                .skillLevel(102)
                .time(Duration.ofMillis(1_500))
                .cooldown(Duration.ofSeconds(6));
    }

    private static PlaceView place(int x, int y, int z) {
        final PlaceView place = mock(PlaceView.class);
        when(place.x()).thenReturn(x);
        when(place.y()).thenReturn(y);
        when(place.z()).thenReturn(z);
        return place;
    }
}
