/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.skill.EffectSettings;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ResourceLock("GameSettings.EFFECTS")
class DispelAbnormalHandlerTest {
    private static final int PLAYER = 1;
    private static final int SUMMON = 2;
    private static final int ICON = 1_204;

    private final ChangedSetting<EffectSettings> dancesMayBeCancelled =
            ChangedSetting.of(GameSettings.EFFECTS, "dances-cancellable=false");
    private final Player player = mock(Player.class);
    private final Summon summon = mock(Summon.class);
    private final EffectList effects = mock(EffectList.class);
    private MockedStatic<Replication> replication;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getEffectList()).thenReturn(effects);
        when(player.hasSummon()).thenReturn(true);
        when(player.getSummon()).thenReturn(summon);
        when(summon.getObjectId()).thenReturn(SUMMON);
        when(summon.getEffectList()).thenReturn(mock(EffectList.class));
    }

    @AfterEach
    void tearDown() {
        replication.close();
        dancesMayBeCancelled.close();
    }

    @Test
    void handle_shouldTakeABuffOff() {
        final BuffInfo buff = buff(_ -> {});
        when(effects.shownAs(ICON)).thenReturn(List.of(buff));

        dispel(PLAYER);

        verify(effects).remove(SkillFinishType.REMOVED, buff);
    }

    @Test
    void handle_shouldTakeABuffOffTheOwnSummon() {
        final BuffInfo buff = buff(_ -> {});
        when(summon.getEffectList().shownAs(ICON)).thenReturn(List.of(buff));

        dispel(SUMMON);

        verify(summon.getEffectList()).remove(SkillFinishType.REMOVED, buff);
    }

    @Test
    void handle_shouldTakeTheFirstThatMayGo_whenTwoHaveTheIcon() {
        final BuffInfo stays = buff(skill -> when(skill.isDebuff()).thenReturn(true));
        final BuffInfo goes = buff(_ -> {});
        when(effects.shownAs(ICON)).thenReturn(List.of(stays, goes));

        dispel(PLAYER);

        verify(effects).remove(SkillFinishType.REMOVED, goes);
        verify(effects, never()).remove(any(), eq(stays));
    }

    static Stream<Named<Consumer<Skill>>> refused() {
        return Stream.of(
                Named.of("a debuff", skill -> when(skill.isDebuff()).thenReturn(true)),
                Named.of(
                        "one that cannot be dispelled",
                        skill -> when(skill.canBeDispeled()).thenReturn(false)),
                Named.of(
                        "one that stays after death",
                        skill -> when(skill.isStayAfterDeath()).thenReturn(true)),
                Named.of(
                        "a transformation",
                        skill -> when(skill.getAbnormalType()).thenReturn(AbnormalType.TRANSFORM)),
                Named.of("a dance", skill -> when(skill.isDance()).thenReturn(true)));
    }

    @ParameterizedTest
    @MethodSource("refused")
    void handle_shouldRefuse(Consumer<Skill> what) {
        final BuffInfo buff = buff(what);
        when(effects.shownAs(ICON)).thenReturn(List.of(buff));

        dispel(PLAYER);

        verify(effects, never()).remove(any(), any());
    }

    @Test
    void handle_shouldTakeADanceOff_whenTheServerAllowsIt() {
        dancesMayBeCancelled.to("dances-cancellable=true");
        final BuffInfo dance = buff(skill -> when(skill.isDance()).thenReturn(true));
        when(effects.shownAs(ICON)).thenReturn(List.of(dance));

        dispel(PLAYER);

        verify(effects).remove(SkillFinishType.REMOVED, dance);
    }

    @Test
    void handle_shouldLeaveOthersAlone() {
        dispel(3);

        verify(effects, never()).shownAs(ICON);
        verify(summon.getEffectList(), never()).shownAs(ICON);
        replication.verifyNoInteractions();
    }

    /** Not at once: a client that asks for it a hundred times is answered once in a pass. */
    @Test
    void handle_shouldShowTheIconsAnewAtTheEndOfThePass_whenTheEffectIsGone() {
        when(effects.shownAs(ICON)).thenReturn(List.of());

        dispel(PLAYER);

        replication.verify(() -> Replication.markChanged(player, StateChange.EFFECTS));
    }

    private void dispel(int handle) {
        new DispelAbnormalHandler().handle(player, new DispelAbnormal(handle, ICON));
    }

    private static BuffInfo buff(Consumer<Skill> what) {
        final Skill skill = mock(Skill.class);
        when(skill.canBeDispeled()).thenReturn(true);
        when(skill.getAbnormalType()).thenReturn(AbnormalType.NONE);
        what.accept(skill);
        final BuffInfo info = mock(BuffInfo.class);
        when(info.getSkill()).thenReturn(skill);
        return info;
    }
}
