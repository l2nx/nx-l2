/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.EffectHandler;
import app.l2nx.highfive.handler.TargetHandler;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.handlers.skill.effects.TakeFort;
import app.l2nx.highfive.scripts.handlers.skill.effects.TakeFortStart;
import app.l2nx.highfive.scripts.handlers.skill.targets.FlagPole;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.util.DocumentSkill;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The skill of the datapack that takes a fort, from the order to its end: three minutes at the flag pole. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FlagDisplayTest {
    private static final int FLAG_DISPLAY = 3318;
    private static final Duration CAST = Duration.ofMinutes(3);

    private final Player leader = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final Fort fort = mock(Fort.class);
    private final FortSiege siege = mock(FortSiege.class);
    private MockedStatic<FortManager> forts;
    private MockedStatic<Geo> geo;
    private StaticObject pole;
    private Skill skill;
    private PlayerAI mind;

    @TempDir
    private Path folder;

    /** The leader of an attacking clan beside the pole, which is their target. */
    @BeforeEach
    void standAtThePole() throws IOException {
        final FortManager manager = mock(FortManager.class);
        when(manager.getFort(any(WorldObject.class))).thenReturn(fort);
        forts = mockStatic(FortManager.class);
        forts.when(FortManager::getInstance).thenReturn(manager);
        geo = mockStatic(Geo.class);
        geo.when(() -> Geo.canSee(any(WorldObject.class), any(WorldObject.class)))
                .thenReturn(true);
        when(fort.getResidenceId()).thenReturn(101);
        when(fort.getSiege()).thenReturn(siege);
        when(siege.isInProgress()).thenReturn(true);
        when(siege.getAttackerClan(clan)).thenReturn(mock(SiegeClan.class));

        final PlayerInventory bag = mock(PlayerInventory.class);
        when(bag.spendTalisman(any())).thenReturn(true);
        when(bag.hasEnergyFor(any())).thenReturn(true);
        when(leader.getObjectId()).thenReturn(1);
        when(leader.isPlayer()).thenReturn(true);
        when(leader.asPlayer()).thenReturn(leader);
        when(leader.asCreature()).thenReturn(leader);
        when(leader.isCreature()).thenReturn(true);
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.getClan()).thenReturn(clan);
        when(leader.getInventory()).thenReturn(bag);
        when(leader.getStat()).thenReturn(mock(PlayerStat.class));
        when(leader.getStatus()).thenReturn(mock(PlayerStatus.class));
        when(leader.getTemplate()).thenReturn(mock(PlayerTemplate.class));
        when(leader.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(leader.getPort()).thenReturn(ClientPort.DETACHED);
        when(leader.isSpawned()).thenReturn(true);
        when(leader.isInWorldWith(any())).thenReturn(true);
        when(leader.checkDoCastConditions(any())).thenReturn(true);
        when(leader.getMagicalAttackRange(any())).thenReturn(85);
        when(leader.getMoveSpeed()).thenReturn(120d);
        when(leader.hasAI()).thenReturn(true);
        when(leader.isInsideRadius2D(any(), anyInt())).thenReturn(true);
        near(true);
        doCallRealMethod().when(leader).doCast(any(Skill.class));

        final Path file = Files.writeString(
                folder.resolve("skill.xml"),
                "<list xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:noNamespaceSchemaLocation=\""
                        + Path.of("data/xsd/skills.xsd").toUri() + "\">" + textOfTheSkill() + "</list>");
        WorldLoopExtension.runInPass(() -> {
            TargetHandler.getInstance().registerHandler(new FlagPole());
            EffectHandler.getInstance().registerHandler(TakeFortStart.class);
            EffectHandler.getInstance().registerHandler(TakeFort.class);
            final DocumentSkill document = new DocumentSkill(file.toFile());
            document.parse();
            skill = document.getSkills().getFirst();
            pole = pole();
            mind = new PlayerAI(leader);
        });
        when(leader.getAI()).thenReturn(mind);
        when(fort.getFlagPole()).thenReturn(pole);
        when(leader.getTarget()).thenReturn(pole);
    }

    @AfterEach
    void release() {
        // Else it would go on in the next test.
        WorldLoopExtension.runInPass(() -> Casts.breakOff(leader));
        forts.close();
        geo.close();
    }

    private static String textOfTheSkill() throws IOException {
        final Matcher skill = Pattern.compile("<skill id=\"" + FLAG_DISPLAY + "\".*?</skill>", Pattern.DOTALL)
                .matcher(Files.readString(Path.of("data/stats/skills/03300-03399.xml")));
        assertThat(skill.find()).isTrue();
        return skill.group();
    }

    private static StaticObject pole() {
        final StaticObject pole = mock(StaticObject.class);
        when(pole.getObjectId()).thenReturn(2);
        when(pole.isSpawned()).thenReturn(true);
        return pole;
    }

    private void near(boolean near) {
        when(leader.isInsideRadius3D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(near);
        when(leader.isInsideRadius3D(any(), anyInt())).thenReturn(near);
    }

    private boolean isAllowed(StaticObject target) {
        when(leader.getTarget()).thenReturn(target);
        return WorldLoopExtension.callInPass(() -> skill.checkCondition(leader, target, false));
    }

    private void order() {
        WorldLoopExtension.runInPass(() -> mind.setIntentionCast(skill, pole));
    }

    private static void let(Duration time) {
        for (Duration left = time; left.isPositive(); left = left.minusMillis(200)) {
            WorldLoopExtension.passAfter(Duration.ofMillis(200));
        }
        // A step planned for "now" runs in the next pass of a later moment.
        WorldLoopExtension.passAfter(Duration.ofMillis(1));
    }

    @Test
    void flagDisplay_shouldGiveTheFortToTheClan_afterItsTime() {
        assertThat(isAllowed(pole)).isTrue();

        order();
        verify(siege).announceToPlayer(any());
        let(CAST.minusSeconds(1));
        verify(fort, never()).endOfSiege(any());
        let(Duration.ofSeconds(1));

        verify(fort).endOfSiege(clan);
    }

    @Test
    void flagDisplay_shouldFail_whenTheLeaderIsNoMoreAtThePole() {
        order();
        near(false);
        let(CAST);

        verify(fort, never()).endOfSiege(any());
    }

    // The way ends a little short of the pole, behind a step of its pedestal.
    @Test
    void flagDisplay_shouldBegin_whenTheWayEndsShortOfThePole() {
        when(leader.isInsideRadius2D(any(), anyInt())).thenAnswer(call -> call.<Integer>getArgument(1) > 100);
        when(leader.isInsideRadius3D(any(), anyInt())).thenAnswer(call -> call.<Integer>getArgument(1) > 100);

        order();

        verify(siege).announceToPlayer(any());
    }

    @Test
    void flagDisplay_shouldBeAimedAtThePoleOfTheFort_andNothingElse() {
        assertThat(targets(pole)).containsExactly(pole);
        assertThat(targets(WorldLoopExtension.callInPass(FlagDisplayTest::pole)))
                .isEmpty();
    }

    private List<WorldObject> targets(StaticObject selected) {
        when(leader.getTarget()).thenReturn(selected);
        return WorldLoopExtension.callInPass(() -> skill.getTargetList(leader));
    }

    @Test
    void flagDisplay_shouldNotBeAllowed_atThePoleOfAnotherFort() {
        assertThat(isAllowed(WorldLoopExtension.callInPass(FlagDisplayTest::pole)))
                .isFalse();
    }
}
