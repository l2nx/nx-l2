/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Wedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.DatapackSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.couple.Couple;
import app.l2nx.highfive.couple.CoupleSettings;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.couple.Weddings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.casting.Casting;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.COUPLE")
@ResourceLock("GameSettings.DATAPACK")
@ResourceLock(WorldLoopExtension.LOCK)
class WeddingTest {
    private static final int ANDROMEDA = 50007;
    private static final int FORMAL_WEAR = 6408;

    private final Weddings weddings = mock(Weddings.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final ChangedSetting<CoupleSettings> settings =
            ChangedSetting.of(GameSettings.COUPLE, "price=500", "formal-wear=false");
    private final Couple couple = mock(Couple.class);
    private final Map<Integer, Player> inTheGame = new HashMap<>();
    private MockedStatic<World> world;
    private ScriptPlay play;
    private PlayerPlay links;
    private Player bride;
    private Player groom;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class, CALLS_REAL_METHODS);
        world.when(() -> World.getPlayer(anyInt())).thenAnswer(call -> inTheGame.get(call.<Integer>getArgument(0)));
        final Wedding script = new Wedding(weddings, casting, speech);
        play = new ScriptPlay(script);
        links = new PlayerPlay(script);
        bride = player("Bride", 1);
        groom = player("Groom", 2);
        when(couple.getPlayer1Id()).thenReturn(1);
        when(couple.getPlayer2Id()).thenReturn(2);
        when(weddings.hold(any(), any())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
        settings.close();
    }

    @Test
    void withoutTheCustomNpcs_shouldRegisterNothing() {
        try (ChangedSetting<DatapackSettings> _ = ChangedSetting.of(GameSettings.DATAPACK, "custom.npcs=false")) {
            final ScriptRegistration on = mock(ScriptRegistration.class);

            new Wedding(weddings, casting, speech).register(on);

            verifyNoInteractions(on);
        }
    }

    private Player player(String name, int objectId) {
        final Player player = play.player();
        when(player.getName()).thenReturn(name);
        when(player.getObjectId()).thenReturn(objectId);
        inTheGame.put(objectId, player);
        return player;
    }

    private void engage() {
        WorldLoopExtension.runInPass(() -> {
            Couples.engage(bride, couple);
            Couples.engage(groom, couple);
        });
    }

    private void atAndromeda(Player who, String link) {
        play.click(who, ANDROMEDA, link);
    }

    @Test
    void andromeda_shouldNameThePrice() {
        play.write("Start.html", "%fee% Adena");

        play.firstTalk(bride, play.npc(ANDROMEDA));

        assertThat(play.pagesOf(bride)).containsExactly("500 Adena");
    }

    @Nested
    class WhoMayNot {
        @ParameterizedTest
        @ValueSource(strings = {"ask", "accept", "decline"})
        void link_shouldTell_whoIsNotEngaged(String link) {
            atAndromeda(bride, link);

            assertThat(play.pagesOf(bride)).containsExactly("NoPartner.html");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"gone", "offline"})
        void link_shouldTell_whosePartnerIsNotInTheGame(String partner) {
            engage();
            if (partner.equals("gone")) {
                inTheGame.remove(2);
            } else {
                when(groom.isOnline()).thenReturn(false);
            }

            atAndromeda(bride, "ask");

            assertThat(play.pagesOf(bride)).containsExactly("NotFound.html");
            assertThat(play.pagesOf(groom)).isEmpty();
        }

        @Test
        void link_shouldTell_whoIsMarried() {
            when(couple.getMaried()).thenReturn(true);
            engage();

            atAndromeda(bride, "ask");

            assertThat(play.pagesOf(bride)).containsExactly("Already.html");
        }

        @ParameterizedTest
        @ValueSource(strings = {"ask", "accept", "decline"})
        void link_shouldTell_whoHasAskedAndWaits(String link) {
            engage();
            atAndromeda(bride, "ask");

            atAndromeda(bride, link);

            assertThat(play.pagesOf(bride)).containsExactly("Requested.html", "WaitForPartner.html");
            verify(groom, never()).tell(ScriptText.MARRIAGE_DECLINED_BY_PARTNER);
        }

        @ParameterizedTest(name = "bride in {0}, groom in {1}: {2}")
        @CsvSource({"6408, 6408, true", "6408, 1, false", "0, 6408, false"})
        void both_shouldBeInFormalWear(int ofTheBride, int ofTheGroom, boolean dressed) {
            settings.to("price=500", "formal-wear=true");
            engage();
            wear(bride, ofTheBride);
            wear(groom, ofTheGroom);

            atAndromeda(bride, "ask");
            assertThat(play.pagesOf(bride)).containsExactly(dressed ? "Requested.html" : "NoFormal.html");
            assertThat(play.pagesOf(groom)).containsExactly(dressed ? "Ask.html" : "NoFormal.html");
        }

        @Test
        void accept_shouldAskForTheVowBeforeTheWear() {
            settings.to("price=500", "formal-wear=true");
            engage();

            atAndromeda(groom, "accept");

            verify(groom).tell(ScriptText.PARTNER_HAS_TO_ASK_AGAIN);
            assertThat(play.pagesOf(groom)).isEmpty();
        }

        @Test
        void accept_shouldMarryNobody_whenTheyHaveChanged() {
            settings.to("price=500", "formal-wear=true");
            engage();
            wear(bride, FORMAL_WEAR);
            wear(groom, FORMAL_WEAR);
            atAndromeda(bride, "ask");
            wear(bride, 1);

            links.click(groom, "accept");

            assertThat(play.pagesOf(groom)).containsExactly("Ask.html", "NoFormal.html");
            assertThat(play.pagesOf(bride)).containsExactly("Requested.html", "NoFormal.html");
            verifyNoInteractions(weddings);
        }

        private void wear(Player who, int itemId) {
            final Item chest = mock(Item.class);
            when(chest.getId()).thenReturn(itemId);
            when(who.getChestArmorInstance()).thenReturn(itemId == 0 ? null : chest);
        }
    }

    @Nested
    class TheQuestion {
        @BeforeEach
        void setUp() {
            engage();
        }

        @Test
        void ask_shouldReachThePartner_onAPageOfNoNpc() {
            play.write("Ask.html", "%player% asks");
            play.write("Requested.html", "%player% is asked");

            atAndromeda(bride, "ask");

            assertThat(play.pagesOf(bride)).containsExactly("Groom is asked");
            final ArgumentCaptor<HtmlDialog> question = ArgumentCaptor.captor();
            verify(groom).showHtml(question.capture());
            assertThat(question.getValue().getHtml()).contains("Bride asks");
            assertThat(question.getValue().getNpcHandle()).isZero();
        }

        @Test
        void ask_shouldShowTheQuestionAgain_whenTheAskedPartnerWantsToMarryToo() {
            atAndromeda(bride, "ask");
            atAndromeda(groom, "ask");
            atAndromeda(groom, "ask");

            assertThat(play.pagesOf(groom)).containsExactly("Ask.html", "Ask.html", "Ask.html");
            assertThat(play.pagesOf(bride)).containsExactly("Requested.html");
        }

        @Test
        void decline_shouldTellBoth_andLetThemAskAgain() {
            atAndromeda(bride, "ask");
            links.click(groom, "decline");
            atAndromeda(bride, "ask");

            assertThat(play.pagesOf(bride)).containsExactly("Requested.html", "Declined.html", "Requested.html");
            assertThat(play.pagesOf(groom)).containsExactly("Ask.html", "Declined.html", "Ask.html");
            verify(groom).tell(ScriptText.MARRIAGE_DECLINED);
            verify(bride).tell(ScriptText.MARRIAGE_DECLINED_BY_PARTNER);
        }

        @Test
        void accept_shouldNotMarry_whenThePartnerHasTakenItBack() {
            links.click(groom, "accept");

            verify(groom).tell(ScriptText.PARTNER_HAS_TO_ASK_AGAIN);
            verifyNoInteractions(weddings);
        }

        @Test
        void accept_shouldTellBothThePrice_whenOneCannotPay() {
            play.write("Adena.html", "%fee%");
            when(weddings.hold(any(), any())).thenReturn(false);
            atAndromeda(bride, "ask");

            links.click(groom, "accept");

            assertThat(play.pagesOf(groom)).containsExactly("Ask.html", "500");
            assertThat(play.pagesOf(bride)).containsExactly("Requested.html", "500");
            verify(bride, never()).tell(ScriptText.MARRIED);
            verifyNoInteractions(casting, speech);
        }

        @ParameterizedTest(name = "at Andromeda: {0}")
        @ValueSource(booleans = {true, false})
        void accept_shouldMarryThem_whereverThePartnerIs(boolean atAndromeda) {
            atAndromeda(bride, "ask");

            if (atAndromeda) {
                atAndromeda(groom, "accept");
            } else {
                links.click(groom, "accept");
            }

            verify(weddings).hold(groom, bride);
            assertThat(play.pagesOf(groom)).containsExactly("Ask.html", "Accepted.html");
            assertThat(play.pagesOf(bride)).containsExactly("Requested.html", "Accepted.html");
            for (Player one : List.of(bride, groom)) {
                verify(one).tell(ScriptText.MARRIED);
                verify(casting).castThemselves(eq(one), argThat(skill -> skill.getSkillId() == 2025));
            }
            verify(speech)
                    .announce(ServerLineShown.announcing(ScriptText.WEDDING_CONGRATULATIONS)
                            .player("Groom")
                            .player("Bride")
                            .build());
            verify(weddings, times(1)).hold(any(), any());
        }

        /** Nobody asks anybody from afar. */
        @Test
        void ask_shouldDoNothing_onAPageOfNoNpc() {
            links.click(bride, "ask");

            assertThat(play.pagesOf(bride)).isEmpty();
            assertThat(play.pagesOf(groom)).isEmpty();
        }
    }
}
