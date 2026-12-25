/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Wedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.couple.Couple;
import app.l2nx.highfive.couple.CoupleManager;
import app.l2nx.highfive.couple.CoupleSettings;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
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
@ResourceLock("GameSettings.COUPLE")
@ResourceLock(WorldLoopExtension.LOCK)
class WeddingTest {
    private final Wedding dialog = mock(Wedding.class, CALLS_REAL_METHODS);
    private final HeldItems items = new HeldItems();
    private final Player bride = player("Bride");
    private final Player groom = player("Groom");
    private final ChangedSetting<CoupleSettings> settings =
            ChangedSetting.of(GameSettings.COUPLE, "price=0", "formal-wear=false");
    private final Couple couple = mock(Couple.class);

    private Player player(String name) {
        final Player player = mock(Player.class);
        items.giveBag(player, 80, 20, 1_000);
        when(player.getName()).thenReturn(name);
        when(player.isOnline()).thenReturn(true);
        return player;
    }

    @BeforeEach
    void engage() {
        doAnswer(call -> call.getArgument(1)).when(dialog).getHtm(any(), anyString());
        final int brideId = bride.getObjectId();
        final int groomId = groom.getObjectId();
        when(couple.getPlayer1Id()).thenReturn(brideId);
        when(couple.getPlayer2Id()).thenReturn(groomId);
        WorldLoopExtension.runInPass(() -> {
            Couples.engage(bride, couple);
            Couples.engage(groom, couple);
        });
    }

    @AfterEach
    void tearDown() {
        settings.close();
        items.close();
    }

    private List<String> answers(Click... clicks) {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class)) {
                for (Player player : List.of(bride, groom)) {
                    final int id = player.getObjectId();
                    world.when(() -> World.getPlayer(id)).thenReturn(player);
                }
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
            hold(500, 700);
            final CoupleManager couples = mock(CoupleManager.class);
            when(couples.getCouple(anyLong())).thenReturn(couple);
            final List<Boolean> inOneMove = new ArrayList<>();
            doAnswer(_ -> inOneMove.add(WorldPartition.writeBehind().isMoving()))
                    .when(couples)
                    .marry(couple);

            final List<String> actual;
            try (MockedStatic<CoupleManager> managers = mockStatic(CoupleManager.class);
                    MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
                managers.when(CoupleManager::getInstance).thenReturn(couples);
                skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
                actual = answers(new Click(bride, "ask"), new Click(groom, "accept"));
            }

            assertThat(actual).containsExactly("Requested.html", "Accepted.html");
            assertThat(inOneMove)
                    .as("they marry in the move that takes the price")
                    .containsExactly(true);
            assertThat(adenaLeft()).containsExactly(0L, 200L);
        }

        @Test
        void onEvent_shouldTakeNothingFromEither_whenOneCannotPay() {
            hold(500, 499);

            final List<String> actual = answers(new Click(bride, "ask"), new Click(groom, "accept"));

            assertThat(actual).containsExactly("Requested.html", "Adena.html");
            verify(couple, never()).marry();
            assertThat(adenaLeft()).containsExactly(500L, 499L);
        }

        private void hold(long ofTheBride, long ofTheGroom) {
            settings.to("price=500", "formal-wear=false");
            final EtcItem adena = items.adena();
            WorldLoopExtension.runInPass(() -> {
                items.hold(bride.getInventory(), adena, ofTheBride);
                items.hold(groom.getInventory(), adena, ofTheGroom);
            });
        }

        private List<Long> adenaLeft() {
            return WorldLoopExtension.callInPass(() -> List.of(
                    bride.getInventory().getAdena(), groom.getInventory().getAdena()));
        }
    }
}
