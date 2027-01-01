/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.Movies;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** The visit as the player sees it is recorded on the booted server. */
@ResourceLock(WorldLoopExtension.LOCK)
class IceQueensCastleTest {
    private static final int JINIA = 32_781;
    private static final int FREYA = 18_847;
    private static final int CASTLE = 300_001;
    /** One for all tests: the script keeps the first it was given. */
    private static final Skill BLIZZARD = mock(Skill.class);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final QuestProgress sirra = mock(QuestProgress.class);
    private final Instance reflection = mock(Instance.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Life life = Lives.begin();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private ScriptPlay play;
    private final InstanceWorld run = mock(InstanceWorld.class);
    private Player witness;

    @BeforeEach
    void setUp() {
        final InstanceManager manager = mock(InstanceManager.class);
        when(manager.getInstance(CASTLE)).thenReturn(reflection);
        when(manager.lifeOf(CASTLE)).thenReturn(life);
        when(manager.getWorld(CASTLE)).thenReturn(run);
        when(manager.getPlayerWorld(any())).thenReturn(run);
        bind(InstanceManager.class, InstanceManager::getInstance, manager);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(BLIZZARD);
        bind(SkillData.class, SkillData::getInstance, skills);
        when(reflection.getTemplateId()).thenReturn(137);
        when(reflection.getDoor(anyInt())).thenReturn(mock(Door.class));

        final Quests quests = mock(Quests.class);
        when(quests.of(any(), any())).thenReturn(sirra);
        play = new ScriptPlay(new IceQueensCastle(
                new Reflections(),
                quests,
                ScriptPlay.timers(),
                spawns,
                mock(Speech.class),
                mock(Movements.class),
                mock(Casting.class),
                mock(NpcAi.class),
                mock(Neighbours.class),
                new Scenes()));
        witness = play.player();
        when(witness.getInstanceId()).thenReturn(CASTLE);
        when(run.getAllowed()).thenReturn(List.of(witness));
        WorldLoopExtension.runInPass(() -> Lives.begin(witness));
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        statics.add(bridge);
    }

    private static boolean isWatching(Player player) {
        return WorldLoopExtension.callInPass(() -> Movies.isWatching(player));
    }

    @AfterEach
    void close() {
        play.close();
        statics.forEach(MockedStatic::close);
    }

    @ParameterizedTest(name = "sent there: {0}")
    @ValueSource(booleans = {true, false})
    void defeat_shouldBeShownToAll_andAdvanceWhoWasSentThere(boolean goesOn) {
        when(sirra.isAtStep(7, 8)).thenReturn(goesOn);
        final Attackable freya = play.npc(FREYA);
        when(freya.getInstanceId()).thenReturn(CASTLE);
        WorldLoopExtension.runInPass(() -> Lives.begin(freya));

        play.finishCast(freya, BLIZZARD);
        assertThat(isWatching(witness)).isFalse();
        play.pass(Duration.ofSeconds(1));

        assertThat(isWatching(witness)).isTrue();
        verify(sirra, times(goesOn ? 1 : 0)).advanceTo(10);
        verify(spawns).despawn(freya);
        verify(witness, never()).teleToLocation(any(), eq(0), eq(0));
        play.pass(Duration.ofSeconds(24));
        verify(witness).teleToLocation(any(), eq(0), eq(0));
        assertThat(play.pagesOf(witness)).isEmpty();
    }

    /** It has fought as the others have. */
    @Test
    void defeat_shouldAdvanceAMemberWhoHasLeftBefore_andLeaveItWhereItIs() {
        final Player gone = play.player();
        when(run.getAllowed()).thenReturn(List.of(gone));
        when(sirra.isAtStep(7, 8)).thenReturn(true);
        final Attackable freya = play.npc(FREYA);
        when(freya.getInstanceId()).thenReturn(CASTLE);
        WorldLoopExtension.runInPass(() -> Lives.begin(freya));

        play.finishCast(freya, BLIZZARD);
        play.pass(Duration.ofSeconds(30));

        verify(sirra).advanceTo(10);
        verify(run).removeAllowed(gone);
        assertThat(isWatching(gone)).isFalse();
        verify(gone, never()).teleToLocation(any(), eq(0), eq(0));
    }

    @ParameterizedTest(name = "has been let in before: {0}")
    @ValueSource(booleans = {false, true})
    void jinia_shouldAskForTheLevel_onlyWhenTheRunBegins(boolean isMember) {
        final Player weak = play.player();
        when(weak.getLevel()).thenReturn(81);
        when(weak.getPort()).thenReturn(ClientPort.DETACHED);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Kain");
        when(weak.getAppearance()).thenReturn(appearance);
        when(run.getTemplateId()).thenReturn(137);
        when(run.getInstanceId()).thenReturn(CASTLE);
        when(InstanceManager.getInstance().getPlayerWorld(weak)).thenReturn(isMember ? run : null);

        play.talk(weak, play.npc(JINIA));

        verify(weak, times(isMember ? 1 : 0)).teleToLocation(any(), eq(CASTLE), eq(0));
        verify(weak, times(isMember ? 0 : 1))
                .tell(MessageShown.builder(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                        .player("Kain")
                        .build());
    }
}
