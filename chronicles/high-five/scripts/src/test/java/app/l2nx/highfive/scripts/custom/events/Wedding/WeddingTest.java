/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Wedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.couple.Couple;
import app.l2nx.highfive.couple.CoupleManager;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WeddingTest {
    private final Wedding dialog = mock(Wedding.class, CALLS_REAL_METHODS);
    private final Player bride = player(1, "Bride");
    private final Player groom = player(2, "Groom");
    private final Couple couple = mock(Couple.class);

    private static Player player(int id, String name) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(id);
        when(player.getName()).thenReturn(name);
        when(player.isOnline()).thenReturn(true);
        return player;
    }

    @BeforeEach
    void engage() {
        doAnswer(call -> call.getArgument(1)).when(dialog).getHtm(any(), anyString());
        when(couple.getPlayer1Id()).thenReturn(1);
        when(couple.getPlayer2Id()).thenReturn(2);
        WorldLoopExtension.runInPass(() -> {
            Couples.engage(bride, couple);
            Couples.engage(groom, couple);
        });
    }

    private List<String> answers(Click... clicks) {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(() -> World.getPlayer(1)).thenReturn(bride);
                world.when(() -> World.getPlayer(2)).thenReturn(groom);
                return Stream.of(clicks)
                        .map(click -> dialog.onEvent(click.event(), null, click.by()))
                        .toList();
            }
        });
    }

    private record Click(Player by, String event) {}

    @Nested
    class OnEvent {
        @Test
        void onEvent_shouldShowTheQuestionAgain_whenTheAskedPartnerWantsToMarryToo() {
            final List<String> actual =
                    answers(new Click(bride, "ask"), new Click(groom, "ask"), new Click(groom, "ask"));

            assertThat(actual).containsExactly("Requested.html", "Ask.html", "Ask.html");
        }

        @Test
        void onEvent_shouldTakeTheFirstAnswer_andLetThePartnerAskAgain() {
            final List<String> actual = answers(
                    new Click(bride, "ask"),
                    new Click(bride, "ask"),
                    new Click(groom, "decline"),
                    new Click(bride, "ask"));

            assertThat(actual)
                    .containsExactly("Requested.html", "WaitForPartner.html", "Declined.html", "Requested.html");
        }

        @Test
        void onEvent_shouldMarryAtTheFirstAccept_whenThePartnerHasAsked() {
            when(bride.reduceAdena(any(), anyLong(), any(), anyBoolean())).thenReturn(true);
            when(groom.reduceAdena(any(), anyLong(), any(), anyBoolean())).thenReturn(true);
            final CoupleManager couples = mock(CoupleManager.class);
            when(couples.getCouple(anyLong())).thenReturn(couple);

            final List<String> actual;
            try (MockedStatic<CoupleManager> managers = mockStatic(CoupleManager.class);
                    MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
                managers.when(CoupleManager::getInstance).thenReturn(couples);
                skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
                actual = answers(new Click(bride, "ask"), new Click(groom, "accept"));
            }

            assertThat(actual).containsExactly("Requested.html", "Accepted.html");
            verify(couple).marry();
        }
    }
}
