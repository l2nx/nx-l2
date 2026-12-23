/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.MacroDeleted;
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
import app.l2nx.protocol.game.p557.serverpackets.SMagicSkillCanceled;
import app.l2nx.protocol.game.p557.serverpackets.SMagicSkillLaunched;
import app.l2nx.protocol.game.p557.serverpackets.SMagicSkillUse;
import app.l2nx.protocol.game.p557.wire.AbnormalIcon;
import app.l2nx.protocol.game.p557.wire.SAbnormalStatusUpdate;
import app.l2nx.protocol.game.p557.wire.SExOlympiadSpelledInfo;
import app.l2nx.protocol.game.p557.wire.SMacroList;
import app.l2nx.protocol.game.p557.wire.SShortBuffStatusUpdate;
import app.l2nx.protocol.game.p557.wire.SShortcutInit;
import app.l2nx.protocol.game.p557.wire.SShortcutRegister;
import app.l2nx.protocol.game.p557.wire.SSkillCoolTime;
import app.l2nx.protocol.game.p557.wire.SSkillList;
import app.l2nx.protocol.game.p557.wire.Shortcut;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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

    private final SkillData skills = mock(SkillData.class);

    @BeforeEach
    void setUp() {
        when(skills.getMaxLevel(3)).thenReturn(37);
    }

    @Test
    void macros_shouldBeListed_andDropped() {
        final Macro heal = new Macro(1_000, 5, "A", "B", "C", List.of(new Macro.Step(MacroType.TEXT, 7, 2, "/target")));
        final List<ViewMapping<?>> rows = new ShortcutMappers(skills).rows();

        assertThat(Rows.packet(rows, new MacroShown(3, 2, heal)))
                .isEqualTo(new SMacroList.Entry(
                        2,
                        new app.l2nx.protocol.game.p557.wire.Macro(
                                1_000,
                                "A",
                                "B",
                                "C",
                                5,
                                List.of(new app.l2nx.protocol.game.p557.wire.Macro.Step(3, 7, 2, "/target")))));
        assertThat(Rows.packet(rows, new MacroShown(3, 0, null))).isEqualTo(new SMacroList.Entry(0, null));
        assertThat(Rows.packet(rows, new MacroDeleted(1_000))).isEqualTo(new SMacroList.Deleted(1_000));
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
    void abnormals_shouldSplitTheLevelOfAnEnchantedSkill() {
        final List<EffectIcon> icons = List.of(new EffectIcon(3, 102, 30), new EffectIcon(4, 1, null));
        final List<AbnormalIcon> expected = List.of(new AbnormalIcon(3, 37, 1_002, 30), new AbnormalIcon(4, 1, 0, -1));
        final List<ViewMapping<?>> rows = new SkillMappers(skills).rows();

        assertThat(Rows.packet(rows, new AbnormalsShown(icons))).isEqualTo(new SAbnormalStatusUpdate(expected));
        assertThat(Rows.packet(rows, new ParticipantAbnormalsShown(9, icons)))
                .isEqualTo(new SExOlympiadSpelledInfo(9, expected));
        assertThat(Rows.packet(rows, new HealingPotionShown(null))).isEqualTo(new SShortBuffStatusUpdate(null));
        assertThat(Rows.packet(rows, new HealingPotionShown(icons.getFirst())))
                .isEqualTo(new SShortBuffStatusUpdate(expected.getFirst()));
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

        assertThat(Rows.packet(new SkillMappers(skills).rows(), event))
                .isEqualTo(SMagicSkillUse.builder()
                        .objectId(7)
                        .targetId(8)
                        .skillId(2_039)
                        .skillLevel(1)
                        .hitTime(1_500)
                        .reuseGroup(-1)
                        .position(new SMagicSkillUse.Point(1, -2, 3))
                        .targetPosition(new SMagicSkillUse.Point(4, 5, -6))
                        .build());
    }

    @Test
    void cooldowns_shouldBeToldInSeconds_neverZero() {
        assertThat(Rows.packet(new SkillMappers(skills).rows(), COOLDOWNS))
                .isEqualTo(new SSkillCoolTime(
                        List.of(new SSkillCoolTime.Entry(3, 37, 300, 61), new SSkillCoolTime.Entry(4, 1, 10, 1))));
    }

    @Test
    void cast_shouldNameItsTimeAndCooldown_andItsPointOnTheGround() {
        final SMagicSkillUse expected = SMagicSkillUse.builder()
                .objectId(7)
                .targetId(8)
                .skillId(3)
                .skillLevel(37)
                .hitTime(1_500)
                .reuseGroup(-1)
                .reuseDelay(6_000)
                .position(new SMagicSkillUse.Point(1, -2, 3))
                .targetPosition(new SMagicSkillUse.Point(4, 5, -6))
                .build();

        assertThat(Rows.packet(new SkillMappers(skills).rows(), cast().build())).isEqualTo(expected);
        assertThat(Rows.packet(
                        new SkillMappers(skills).rows(),
                        cast().point(new CastPoint(10, -11, 12)).build()))
                .isEqualTo(expected.toBuilder()
                        .groundTarget(0xFFFF)
                        .groundPoint(new SMagicSkillUse.Point(10, -11, 12))
                        .build());
    }

    @Test
    void launch_shouldPackTheEnchantIntoTheLevel() {
        assertThat(Rows.packet(new SkillMappers(skills).rows(), new CastLaunched(7, 3, 102, IntImmutableList.of(8, 9))))
                .isEqualTo(new SMagicSkillLaunched(0, 7, 3, (1_002 << 16) | 37, List.of(8, 9)));
    }

    @Test
    void cancel_shouldNameTheCaster() {
        assertThat(Rows.packet(new SkillMappers(skills).rows(), new CastCancelled(7)))
                .isEqualTo(new SMagicSkillCanceled(7));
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
