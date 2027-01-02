/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.custom.Transmog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.communityboard.view.BoardClosed;
import app.l2nx.highfive.communityboard.view.BoardShown;
import app.l2nx.highfive.config.DatapackSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.CollectedLooks;
import app.l2nx.highfive.item.CollectedLooks.Look;
import app.l2nx.highfive.item.CollectedLooks.Outcome;
import app.l2nx.highfive.item.CollectedLooks.Result;
import app.l2nx.highfive.item.TransmogSettings;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
@ResourceLock("GameSettings.TRANSMOG")
class TransmogTest {
    private static final int ZUMZI = 900_009;
    private static final String BOARD = "900009-03.html";
    private static final String NO_LOOKS = "900009-02.html";
    private static final Path PAGES = Path.of("data/scripts/custom/Transmog");
    private static final Pattern LOOK =
            Pattern.compile("action=\"bypass Script Transmog look (\\d+)\">Look (\\d+)</a>");

    private final CollectedLooks looks = mock(CollectedLooks.class);
    private final Transmog script = new Transmog(looks);
    private ChangedSetting<TransmogSettings> setting;
    private ScriptPlay play;
    private PlayerPlay players;
    private Player player;
    private Attackable zumzi;

    @BeforeEach
    void open() throws IOException {
        setting = ChangedSetting.of(GameSettings.TRANSMOG, "enabled=true");
        meetZumzi();
    }

    private void meetZumzi() throws IOException {
        play = new ScriptPlay(script);
        players = new PlayerPlay(play, script);
        play.write(BOARD, Files.readString(PAGES.resolve(BOARD)));
        player = play.player();
        zumzi = play.npc(ZUMZI);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
    }

    @AfterEach
    void close() {
        play.close();
        setting.close();
    }

    @Test
    void withoutTheCustomNpcs_shouldRegisterNothing() {
        try (ChangedSetting<DatapackSettings> _ = ChangedSetting.of(GameSettings.DATAPACK, "custom.npcs=false")) {
            final ScriptRegistration on = mock(ScriptRegistration.class);

            script.register(on);

            verifyNoInteractions(on);
        }
    }

    private void collected(BodyPart part, int count) {
        when(looks.of(player, part))
                .thenReturn(IntStream.rangeClosed(1, count)
                        .mapToObj(TransmogTest::look)
                        .toList());
    }

    private static Look look(int id) {
        return Look.builder().id(id).name("Look " + id).icon("icon." + id).build();
    }

    private void click(String... links) {
        for (String link : links) {
            play.click(player, zumzi, link);
        }
    }

    private String board() {
        final ArgumentCaptor<BoardShown> boards = ArgumentCaptor.forClass(BoardShown.class);
        verify(player, atLeast(1)).tell(boards.capture());
        return boards.getValue().html();
    }

    private void assertBoard(String title, int first, int last) {
        final String board = board();
        assertThat(board).contains(">" + title + "<").doesNotContain("%");
        assertThat(LOOK.matcher(board).results().map(shown -> Integer.parseInt(shown.group(2))))
                .containsExactlyElementsOf(
                        IntStream.rangeClosed(first, last).boxed().toList());
        assertThat(LOOK.matcher(board).results().map(shown -> Integer.parseInt(shown.group(1))))
                .as("the places in the links")
                .containsExactlyElementsOf(
                        IntStream.rangeClosed(1, last - first + 1).boxed().toList());
    }

    @Test
    void firstTalk_shouldOpenTheGreeting_andTheMenuTheParts() {
        play.firstTalk(player, zumzi);
        click("menu");

        assertThat(play.pagesOf(player)).containsExactly("900009.html", "900009-01.html");
    }

    @Nested
    class Collected {
        private static final int SWORD = 20_000_311;

        private final Item sword = mock(Item.class);

        @BeforeEach
        void forge() {
            final ItemTemplate template = mock(ItemTemplate.class);
            when(template.getId()).thenReturn(SWORD);
            when(sword.getTemplate()).thenReturn(template);
        }

        @Test
        void itemReceived_shouldTellOfANewLook() {
            when(looks.collect(player, sword)).thenReturn(true);

            players.receive(player, sword);

            verify(player)
                    .tell(ServerLineShown.saying(ChatType.WHISPER, "[Transmog]", ScriptText.TRANSMOG_COLLECTED)
                            .item(SWORD)
                            .build());
        }

        @Test
        void itemReceived_shouldSayNothing_ofALookThePlayerHas() {
            players.receive(player, sword);

            verify(looks).collect(player, sword);
            verify(player, never()).tell(isA(ServerLineShown.class));
        }

        @Test
        void itemReceived_shouldCollectNothing_whenTheSettingIsOff() throws IOException {
            play.close();
            setting.to("enabled=false");
            meetZumzi();

            players.receive(player, sword);

            verify(looks, never()).collect(any(), any());
        }
    }

    @Nested
    class Board {
        @ParameterizedTest
        @EnumSource(
                names = {
                    "R_HAND",
                    "L_HAND",
                    "LR_HAND",
                    "FULL_ARMOR",
                    "CHEST",
                    "LEGS",
                    "GLOVES",
                    "FEET",
                    "BACK",
                    "HAIR",
                    "HAIR2",
                    "HAIRALL",
                    "ALLDRESS"
                })
        void part_shouldHaveALink_andOpenItsLooksOnTheBoard(BodyPart part) throws IOException {
            assertThat(Files.readString(PAGES.resolve("900009-01.html")))
                    .contains("<a action=\"bypass Script Transmog " + part + "\">");
            collected(part, 1);

            click(part.name());

            assertBoard("Transmog (1 of 1)", 1, 1);
            assertThat(board()).contains("<img src=\"icon.1\" width=32 height=32>");
            assertThat(play.pagesOf(player)).isEmpty();
        }

        @Test
        void part_shouldSayThatThereIsNothing_withoutALook() {
            click("CHEST");

            assertThat(play.pagesOf(player)).containsExactly(NO_LOOKS);
            verify(player, never()).tell(isA(BoardShown.class));
        }

        @Test
        void remove_shouldTakeOffTheOnlyLook_whenItsItemIsGone() throws IOException {
            assertThat(Files.readString(PAGES.resolve(NO_LOOKS)))
                    .contains("<a action=\"bypass Script Transmog remove\">Remove Transmog</a>");
            when(looks.remove(player, BodyPart.LEGS)).thenReturn(new Outcome(Result.REMOVED, look(7)));

            click("LEGS", "remove");

            verify(player)
                    .tell(ServerTextShown.builder(ScriptText.TRANSMOG_REMOVED)
                            .text("Look 7")
                            .build());
            assertThat(play.pagesOf(player)).containsExactly(NO_LOOKS, NO_LOOKS);
        }

        @Test
        void part_shouldCloseTheBoardOfThePreviousPart_withoutALook() {
            collected(BodyPart.CHEST, 1);
            when(looks.remove(player, BodyPart.LEGS)).thenReturn(new Outcome(Result.UNCHANGED, null));
            click("CHEST");
            verify(player, never()).tell(BoardClosed.INSTANCE);

            click("LEGS");

            verify(player).tell(BoardClosed.INSTANCE);
            assertThat(play.pagesOf(player)).containsExactly(NO_LOOKS);

            click("remove");

            verify(looks).remove(player, BodyPart.LEGS);
        }

        @ParameterizedTest
        @CsvSource({
            "16, 1, 1, 1, 16",
            "17, 1, 2, 1, 16",
            "17, 2, 2, 17, 17",
            "32, 1, 2, 1, 16",
            "32, 2, 2, 17, 32",
            "33, 1, 3, 1, 16",
            "33, 2, 3, 17, 32",
            "33, 3, 3, 33, 33",
        })
        void next_shouldTurnToThePage(int collected, int page, int pages, int first, int last) {
            collected(BodyPart.CHEST, collected);
            click("CHEST");

            IntStream.range(1, page).forEach(_ -> click("next"));

            assertBoard("Transmog (" + page + " of " + pages + ")", first, last);
        }

        @Test
        void next_shouldStayOnTheLastPage() {
            collected(BodyPart.CHEST, 17);

            click("CHEST", "next", "next");

            assertBoard("Transmog (2 of 2)", 17, 17);
        }

        @Test
        void previous_shouldTurnBack_andStayOnTheFirstPage() {
            collected(BodyPart.CHEST, 33);

            click("CHEST", "next", "next", "previous");
            assertBoard("Transmog (2 of 3)", 17, 32);

            click("previous", "previous");
            assertBoard("Transmog (1 of 3)", 1, 16);
        }

        @Test
        void board_shouldOfferTheThreeLinksOfThePage() {
            collected(BodyPart.CHEST, 1);

            click("CHEST");

            assertThat(board())
                    .contains(
                            "<a action=\"bypass Script Transmog previous\">Previous</a>",
                            "<a action=\"bypass Script Transmog remove\">Remove Transmog</a>",
                            "<a action=\"bypass Script Transmog next\">Next</a>");
        }
    }

    @Nested
    class Change {
        @BeforeEach
        void openTheSecondPage() {
            collected(BodyPart.CHEST, 33);
            when(looks.give(any(), any(), anyInt())).thenReturn(new Outcome(Result.UNCHANGED, null));
            click("CHEST", "next");
            clearInvocations(player);
        }

        private void assertSamePageAgain() {
            assertBoard("Transmog (2 of 3)", 17, 32);
        }

        @Test
        void look_shouldGiveTheOneAtItsPlace() {
            for (int place = 1; place <= 16; place++) {
                click("look " + place);

                verify(looks).give(player, BodyPart.CHEST, 16 + place);
            }
            assertSamePageAgain();
        }

        @Test
        void look_shouldNameTheNewLook() {
            when(looks.give(player, BodyPart.CHEST, 17)).thenReturn(new Outcome(Result.GIVEN, look(17)));

            click("look 1");

            verify(player)
                    .tell(ServerTextShown.builder(ScriptText.TRANSMOG_SET)
                            .text("Look 17")
                            .build());
            assertSamePageAgain();
        }

        @Test
        void remove_shouldNameTheLookThatIsGone() {
            when(looks.remove(player, BodyPart.CHEST)).thenReturn(new Outcome(Result.REMOVED, look(7)));

            click("remove");

            verify(player)
                    .tell(ServerTextShown.builder(ScriptText.TRANSMOG_REMOVED)
                            .text("Look 7")
                            .build());
            assertSamePageAgain();
        }

        @ParameterizedTest
        @EnumSource(
                value = Result.class,
                names = {"NOTHING_WORN", "NOT_PAID", "UNCHANGED"})
        void outcome_shouldOnlySayThatNothingIsWorn(Result result) {
            when(looks.give(player, BodyPart.CHEST, 17)).thenReturn(new Outcome(result, null));
            when(looks.remove(player, BodyPart.CHEST)).thenReturn(new Outcome(result, null));

            click("look 1", "remove");

            verify(player, times(result == Result.NOTHING_WORN ? 2 : 0)).tell(ScriptText.TRANSMOG_SLOT_EMPTY);
            verify(player, never()).tell(isA(ServerTextShown.class));
            assertSamePageAgain();
        }
    }
}
