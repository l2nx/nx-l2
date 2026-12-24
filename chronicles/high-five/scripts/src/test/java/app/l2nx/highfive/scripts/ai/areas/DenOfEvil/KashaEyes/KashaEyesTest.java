/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.DenOfEvil.KashaEyes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.zone.form.ZoneCylinder;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The rooms are those of the datapack. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KashaEyesTest {
    private static final int MIDDLE = 32656;
    private static final int FIRST_ZONE = 200_111;
    private static final int ROOMS = 11;
    private static final Map<Integer, Integer> SKILL_OF = Map.of(18812, 6150, 18813, 6152, 18814, 6154);
    private static final Duration RETURN = Duration.ofSeconds(15);
    private static final Duration COUNTDOWN = Duration.ofMinutes(2);

    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Map<Integer, Area> areas = new HashMap<>();
    private final Map<Location, Attackable> eyes = new HashMap<>();
    private final Map<Integer, Npc> byHandle = new HashMap<>();
    private final List<Creature> betrayed = new ArrayList<>();
    private final List<Npc> dead = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private int nextHandle = 1_000;
    private ScriptPlay play;

    /** Remembers what is said in it, and says who is inside as the test wants. */
    private static final class Area extends EffectZone {
        private final List<MessageKey> told = new ArrayList<>();
        private final List<Creature> inside = new ArrayList<>();

        private Area(int id) {
            super(id);
        }

        @Override
        public void tell(ViewEvent event) {
            told.add(((MessageShown) event).key());
        }

        @Override
        public List<Creature> getCharactersInside() {
            return List.copyOf(inside);
        }
    }

    @BeforeEach
    void setUp() throws IOException {
        readTheRooms();
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt(), eq(EffectZone.class)))
                .thenAnswer(call -> areas.get(call.<Integer>getArgument(0)));
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);
        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.findObject(anyInt())).thenAnswer(call -> byHandle.get(call.<Integer>getArgument(0)));
        statics.add(world);

        when(spawns.spawn(anyInt(), any(Location.class))).thenAnswer(call -> {
            final Attackable eye = npc(call.getArgument(0));
            eyes.put(call.getArgument(1), eye);
            return eye;
        });
        doAnswer(call -> {
                    call.<Iterable<Creature>>getArgument(0).forEach(betrayed::add);
                    return null;
                })
                .when(casting)
                .strikeEach(any(), any());
        doAnswer(call -> {
                    call.<Iterable<Npc>>getArgument(0).forEach(dead::add);
                    return null;
                })
                .when(death)
                .killEach(any());
        play = new ScriptPlay(new KashaEyes(spawns, ai, casting, death, ScriptPlay.timers()));
    }

    @AfterEach
    void tearDown() {
        play.close();
        statics.forEach(MockedStatic::close);
    }

    private void readTheRooms() throws IOException {
        final Pattern zone = Pattern.compile(
                "<zone name=\"Den of Evil \\d+\" id=\"(\\d+)\" type=\"EffectZone\" shape=\"Cylinder\""
                        + " minZ=\"(-?\\d+)\" maxZ=\"(-?\\d+)\" rad=\"(\\d+)\".*?<node X=\"(-?\\d+)\" Y=\"(-?\\d+)\"",
                Pattern.DOTALL);
        final List<MatchResult> found = zone.matcher(Files.readString(Path.of("data/zones/zone.xml")))
                .results()
                .toList();
        WorldLoopExtension.runInPass(() -> found.forEach(match -> {
            final Area area = new Area(number(match, 1));
            area.setZone(new ZoneCylinder(
                    number(match, 5), number(match, 6), number(match, 2), number(match, 3), number(match, 4)));
            areas.put(area.getId(), area);
        }));
    }

    private static int number(MatchResult match, int group) {
        return Integer.parseInt(match.group(group));
    }

    private Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.isMonster()).thenReturn(true);
        byHandle.put(handle, npc);
        return npc;
    }

    private Attackable middleAt(int x, int y, int z) {
        final Attackable middle = npc(MIDDLE);
        when(middle.getX()).thenReturn(x);
        when(middle.getY()).thenReturn(y);
        when(middle.getZ()).thenReturn(z);
        play.spawn(middle);
        return middle;
    }

    /** The second room, with nobody in it but its eyes. */
    private Area room() {
        middleAt(63_089, -106_595, -2_384);
        return areas.get(FIRST_ZONE + 1);
    }

    /** Kills eyes until all four are of the kind of the first one, and leaves the countdown at its beginning. */
    private int fourOfAKind() {
        final Location first = eyes.keySet().iterator().next();
        final int kind = eyes.get(first).getId();
        for (Location corner : List.copyOf(eyes.keySet())) {
            while (eyes.get(corner).getId() != kind) {
                play.die(eyes.get(corner));
                play.pass(RETURN);
            }
        }
        return kind;
    }

    private int levelOf(Area area, int kind) {
        return WorldLoopExtension.callInPass(() -> area.getSkillLevel(SKILL_OF.get(kind)));
    }

    private void assertLevelsFollowTheEyes(Area area) {
        SKILL_OF.keySet()
                .forEach(kind -> assertThat(levelOf(area, kind)).isEqualTo((int) eyes.values().stream()
                        .filter(eye -> eye.getId() == kind)
                        .count()));
    }

    @Test
    void everyRoomOfTheDatapack_shouldHaveOneMiddle_andFourEyesInside() throws IOException {
        final Pattern middle =
                Pattern.compile("<npc id=\"" + MIDDLE + "\" x=\"(-?\\d+)\" y=\"(-?\\d+)\" z=\"(-?\\d+)\"");
        try (Stream<Path> files = Files.walk(Path.of("data/spawns"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                middle.matcher(Files.readString(file))
                        .results()
                        .forEach(match -> middleAt(number(match, 1), number(match, 2), number(match, 3)));
            }
        }

        assertThat(areas).hasSize(ROOMS);
        assertThat(eyes).hasSize(ROOMS * 4);
        WorldLoopExtension.runInPass(() -> assertThat(areas.values())
                .allSatisfy(area ->
                        assertThat(eyes.keySet()).filteredOn(area::isInsideZone).hasSize(4)));
    }

    @Test
    void curses_shouldBeAsStrongAsTheirKindIsFrequent() {
        final Area area = room();
        assertLevelsFollowTheEyes(area);
        final Location corner = eyes.keySet().iterator().next();
        final Attackable killed = eyes.get(corner);
        final int before = levelOf(area, killed.getId());

        play.die(killed);

        assertThat(levelOf(area, killed.getId())).isEqualTo(before - 1);
        play.pass(RETURN);
        assertThat(eyes.get(corner)).isNotSameAs(killed);
        assertLevelsFollowTheEyes(area);
    }

    @Test
    void eyes_shouldNotFight() {
        room();

        eyes.values().forEach(eye -> {
            verify(ai).pause(eye);
        });
    }

    @Test
    void players_shouldBeWarnedOfTwoThreeAndFourOfAKind() {
        final Area area = room();

        fourOfAKind();

        assertThat(area.told)
                .containsSubsequence(
                        MessageKey.THE_KASHA_S_EYE_GIVES_YOU_A_STRANGE_FEELING,
                        MessageKey
                                .I_CAN_FEEL_THAT_THE_ENERGY_BEING_FLOWN_IN_THE_KASHA_S_EYE_IS_GETTING_STRONGER_RAPIDLY,
                        MessageKey.KASHA_S_EYE_PITCHES_AND_TOSSES_LIKE_IT_S_ABOUT_TO_EXPLODE)
                .endsWith(MessageKey.KASHA_S_EYE_PITCHES_AND_TOSSES_LIKE_IT_S_ABOUT_TO_EXPLODE);
        final int told = area.told.size();
        play.die(eyes.values().iterator().next());
        assertThat(area.told).as("a weaker curse is no warning").hasSize(told);
    }

    @Test
    void fourOfAKind_shouldExplode() {
        final Area area = room();
        final int kind = fourOfAKind();
        final List<Attackable> exploding = List.copyOf(eyes.values());
        final Player player = mock(Player.class);
        when(player.isPlayable()).thenReturn(true);
        final Summon summon = mock(Summon.class);
        when(summon.isPlayable()).thenReturn(true);
        final Npc orc = npc(22_692);
        final Npc middle = npc(MIDDLE);
        area.inside.addAll(List.of(player, summon, orc, middle));
        area.inside.addAll(exploding);

        play.pass(COUNTDOWN.minusSeconds(1));
        assertThat(dead).isEmpty();
        play.pass(Duration.ofSeconds(1));

        assertThat(betrayed).containsExactly(player, summon);
        assertThat(dead)
                .containsAll(exploding)
                .contains(orc)
                .doesNotContain(middle)
                .hasSize(5);
        assertThat(levelOf(area, kind)).isZero();
        play.pass(RETURN);
        assertThat(eyes.values()).hasSize(4).doesNotContainAnyElementsOf(exploding);
        assertLevelsFollowTheEyes(area);
    }

    @Test
    void anEyeKilledInTheMomentOfTheExplosion_shouldComeBackOnce() {
        room();
        fourOfAKind();
        final Attackable late = eyes.values().iterator().next();
        play.pass(COUNTDOWN);
        final int before = nextHandle;

        play.die(late);
        play.pass(RETURN);

        assertThat(nextHandle - before).isEqualTo(4);
    }

    @Test
    void anEyeKilledInTime_shouldStopTheCountdown_andTheNextOneShouldBeginAnew() {
        room();
        fourOfAKind();
        play.pass(COUNTDOWN.minusSeconds(1));

        play.die(eyes.values().iterator().next());
        play.pass(RETURN);
        fourOfAKind();

        play.pass(COUNTDOWN.minusSeconds(1));
        assertThat(dead).isEmpty();
        play.pass(Duration.ofSeconds(1));
        assertThat(dead).hasSize(4);
    }
}
