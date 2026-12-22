/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.command;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.PageLinks;
import app.l2nx.highfive.html.UntypedLinks;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FollowLinkHandlerTest {
    private static final int NPC = 7;
    private static final int TEMPLATE = 30_001;
    private static final String UNTYPED = "TerritoryStatus";
    private static final String SHOP = "Buy 382 $discount";

    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);
    private final FloodProtectors flood = mock(FloodProtectors.class);
    private final UntypedLinks untyped = mock(UntypedLinks.class);
    private final DialogActionHandler<OpenShop> shop = shopHandler();
    private final FollowLinkHandler handler = new FollowLinkHandler(List.of(shop), untyped);
    private MockedStatic<World> world;

    @BeforeEach
    void showThePageOfAnNpcInReach() {
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(flood);
        when(flood.canUseServerBypass()).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        final DialogWindows dialogs = new DialogWindows();
        when(player.getDialogs()).thenReturn(dialogs);
        when(npc.isNpc()).thenReturn(true);
        when(npc.asNpc()).thenReturn(npc);
        when(npc.getId()).thenReturn(TEMPLATE);
        world = mockStatic(World.class);
        world.when(() -> World.findObject(NPC)).thenReturn(npc);
        WorldLoopExtension.runInPass(() -> dialogs.open(
                HtmlActionScope.NPC_HTML,
                NPC,
                PageLinks.of("<a action=\"bypass " + UNTYPED + "\"><a action=\"bypass -h " + SHOP + "\">", null)));
    }

    @AfterEach
    void closeStatics() {
        world.close();
    }

    @Test
    void handle_shouldRunTheHandlerOfTheAction_withTheNpcAndTheInput() {
        follow("Buy 382 cheap");

        verify(shop).follow(player, npc, new OpenShop(382), "cheap");
        verify(untyped, never()).follow(any(), any(), any());
    }

    @Test
    void handle_shouldTakeTheOldRoute_whenTheActionHasNoHandler() {
        follow(UNTYPED);

        verify(untyped).follow(player, npc, UNTYPED);
    }

    @Test
    void handle_shouldRefuse_whenNoOpenWindowOffersTheLink() {
        follow("Buy 1");

        verify(untyped).refused(player, "Buy 1");
        verify(shop, never()).follow(any(), any(), any(), any());
    }

    @Test
    void handle_shouldRefuse_whenTheClientFloods() {
        when(flood.canUseServerBypass()).thenReturn(false);

        follow(UNTYPED);

        verifyNoInteractions(untyped);
    }

    @Test
    void handle_shouldRunACommandTheClientBuilds_withoutAPage() {
        when(untyped.followBuiltByClient(player, "_diary?class=88&page=1")).thenReturn(true);

        follow("_diary?class=88&page=1");

        verify(untyped, never()).follow(any(), any(), any());
        verify(untyped, never()).refused(any(), any());
    }

    static Stream<Named<Consumer<FollowLinkHandlerTest>>> outOfReach() {
        return Stream.of(
                Named.of(
                        "too far",
                        test -> when(test.player.calculateDistance3D(test.npc))
                                .thenReturn(Npc.INTERACTION_DISTANCE + 1.0)),
                Named.of("dead", test -> when(test.npc.isDead()).thenReturn(true)),
                Named.of(
                        "another instance",
                        test -> when(test.npc.getInstanceId()).thenReturn(5)),
                Named.of(
                        "another npc under its handle",
                        test -> when(test.npc.getId()).thenReturn(TEMPLATE + 1)),
                Named.of(
                        "gone",
                        test -> test.world.when(() -> World.findObject(NPC)).thenReturn(null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("outOfReach")
    void handle_shouldDoNothing_whenTheNpcCannotAnswerAnyMore(Consumer<FollowLinkHandlerTest> change) {
        change.accept(this);

        follow(UNTYPED);

        verify(untyped, never()).follow(any(), any(), any());
    }

    @Test
    void handle_shouldTakeTheNpcFromTheLink_whenThePageHasNone() {
        WorldLoopExtension.runInPass(() -> player.getDialogs()
                .open(HtmlActionScope.NPC_HTML, 0, PageLinks.of("<a action=\"bypass npc_7_Buy 1\">", null)));

        follow("npc_7_Buy 1");

        verify(shop).follow(player, npc, new OpenShop(1), null);
    }

    @Test
    void constructor_shouldFail_whenTwoHandlersClaimOneType() {
        final List<DialogActionHandler<?>> two = List.of(shop, shopHandler());

        assertThatThrownBy(() -> new FollowLinkHandler(two, untyped)).isInstanceOf(IllegalStateException.class);
    }

    private void follow(String link) {
        WorldLoopExtension.runInPass(() -> handler.handle(player, new FollowLink(link)));
    }

    @SuppressWarnings("unchecked")
    private static DialogActionHandler<OpenShop> shopHandler() {
        final DialogActionHandler<OpenShop> shop = mock(DialogActionHandler.class);
        when(shop.actionType()).thenReturn(OpenShop.class);
        return shop;
    }
}
