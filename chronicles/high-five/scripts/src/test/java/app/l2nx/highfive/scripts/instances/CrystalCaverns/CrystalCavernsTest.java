/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrystalCavernsTest {
    private static final int CAVERNS = 10;
    private static final int GUIDE = 32_281;
    private static final int LOHAN = 22_275;
    private static final int PROVO = 22_277;
    private static final int CONTAMINATED_CRYSTAL = 9_690;
    private static final int DOOR_OF_THE_HALLS = 24_220_021;
    private static final int OPEN_WORLD = 0;

    private static final Location ENTRANCE = new Location(143_348, 148_707, -11_972);
    private static final Location PLACE_OF_THE_GUIDE = new Location(143_172, 148_894, -11_975);

    private final Items items = mock(Items.class);
    private MockedStatic<Doors> doors;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        doors = mockStatic(Doors.class);
        stage = new DungeonStage();
        stage.group("beforeTheGates", LOHAN, PROVO);
        final Parties parties = new Parties();
        play = stage.play(new CrystalCaverns(
                new Reflections(), new Caverns(parties, items, stage.spawns()), parties, items, stage.spawns()));
        leader = stage.player("Leader");
        member = stage.player("Member");
        stage.party(leader, member);
        for (Player player : List.of(leader, member)) {
            when(player.getLevel()).thenReturn(78);
            when(items.has(player, CONTAMINATED_CRYSTAL)).thenReturn(true);
        }
        when(member.getX()).thenReturn(1_000);
    }

    @AfterEach
    void close() {
        doors.close();
        stage.close();
    }

    private void layHandsOnTheSphere(Player player) {
        play.talk(player, GUIDE);
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private Attackable guideInside() {
        layHandsOnTheSphere(leader);
        final Attackable guide = stage.last(GUIDE);
        when(guide.isSpawned()).thenReturn(true);
        return guide;
    }

    @Nested
    class Entry {
        private void isRefusedNamingTheMember(MessageKey reason) {
            final MessageShown refusal = MessageShown.builder(reason)
                    .player(member.getAppearance().getVisibleName())
                    .build();

            layHandsOnTheSphere(leader);

            verify(leader).tell(refusal);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void party_shouldBeWelcomedInARunOfItsOwn_whereTheGuideWaits() {
            layHandsOnTheSphere(leader);

            assertThat(stage.templatesOfTheRuns()).containsExactly(CAVERNS);
            for (Player player : List.of(leader, member)) {
                verify(player).teleToLocation(ENTRANCE, run(), 0);
                verify(player).tell(ScriptText.WELCOME_TO_CRYSTAL_CAVERNS);
            }
            verify(stage.spawns()).spawn(GUIDE, PLACE_OF_THE_GUIDE, run());
            assertThat(stage.calledGroups()).isEmpty();
            verify(items, never()).take(any(), anyInt(), anyLong());
        }

        @Test
        void party_shouldBeRefused_whenAMemberIsBelowTheLevel() {
            when(member.getLevel()).thenReturn(77);

            isRefusedNamingTheMember(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        }

        @Test
        void party_shouldBeRefused_whenAMemberHasNoContaminatedCrystal() {
            when(items.has(member, CONTAMINATED_CRYSTAL)).thenReturn(false);

            isRefusedNamingTheMember(MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
        }

        @Test
        void party_shouldBeRefused_whenAMemberIsTooFarAway() {
            when(member.getX()).thenReturn(1_001);

            isRefusedNamingTheMember(
                    MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
        }

        @Test
        void player_shouldBeRefused_withoutAParty() {
            when(leader.getParty()).thenReturn(null);

            layHandsOnTheSphere(leader);

            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void member_shouldBeRefused_whoDoesNotLeadTheParty() {
            layHandsOnTheSphere(member);

            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void gameMaster_shouldEnterAlone_withoutACrystal() {
            when(leader.isGM()).thenReturn(true);
            when(leader.getParty()).thenReturn(null);
            when(items.has(leader, CONTAMINATED_CRYSTAL)).thenReturn(false);

            layHandsOnTheSphere(leader);

            verify(leader).teleToLocation(ENTRANCE, run(), 0);
            verify(leader).tell(ScriptText.WELCOME_TO_CRYSTAL_CAVERNS);
        }

        @Test
        void member_shouldComeBackIntoTheSameRun_withoutAnotherGuide() {
            layHandsOnTheSphere(leader);
            stage.put(member, OPEN_WORLD);
            when(items.has(member, CONTAMINATED_CRYSTAL)).thenReturn(false);

            layHandsOnTheSphere(member);

            verify(member, times(2)).teleToLocation(ENTRANCE, run(), 0);
            verify(member).tell(ScriptText.WELCOME_TO_CRYSTAL_CAVERNS);
            assertThat(stage.templatesOfTheRuns()).hasSize(1);
            assertThat(stage.npcs(GUIDE)).hasSize(1);
        }
    }

    @Nested
    class Guide {
        @Test
        void guide_shouldTellOfTheCaverns_atTheEntrance() {
            play.firstTalk(leader, play.npc(GUIDE));

            assertThat(play.pagesOf(leader)).containsExactly("32281-outside.htm");
        }

        @Test
        void guide_shouldOfferTheWays_inside() {
            play.firstTalk(member, guideInside());

            assertThat(play.pagesOf(member)).containsExactly("32281.htm");
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "32281-outside.htm, bypass -h Script CrystalCaverns",
            "32281-outside.htm, bypass npc_%objectId%_Chat 1",
            "32281.htm, bypass -h Script CrystalCaverns EmeraldSteam"
        })
        void page_shouldHaveTheLink(String page, String link) throws IOException {
            assertThat(Files.readString(
                            Path.of("data/scripts/instances/CrystalCaverns").resolve(page)))
                    .contains("\"" + link + "\"");
        }
    }

    @Nested
    class HallsBeforeTheGatekeepers {
        private final Door door = mock(Door.class);

        private Attackable guideBeforeTheDoor() {
            final Attackable guide = guideInside();
            final Instance caverns = stage.dungeon();
            when(caverns.getDoor(DOOR_OF_THE_HALLS)).thenReturn(door);
            return guide;
        }

        @Test
        void choice_shouldFillTheHalls_openTheirDoor_andSendTheGuideAway() {
            final Attackable guide = guideBeforeTheDoor();

            play.click(member, guide, "EmeraldSteam");

            assertThat(stage.calledGroups()).containsExactly("beforeTheGates");
            doors.verify(() -> Doors.open(door));
            verify(stage.spawns()).despawn(guide);
        }

        @Test
        void choice_shouldDoNothing_onceTheGuideHasGone() {
            final Attackable guide = guideBeforeTheDoor();
            when(guide.isSpawned()).thenReturn(false);

            play.click(member, guide, "EmeraldSteam");

            assertThat(stage.calledGroups()).isEmpty();
            doors.verify(() -> Doors.open(any()), never());
        }
    }
}
