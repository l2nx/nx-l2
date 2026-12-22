/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.html.DialogAction.AdminCommand;
import app.l2nx.highfive.html.DialogAction.OpenBoardPage;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** An action that runs on a page of no NPC says so itself; every other one is refused there. */
class DialogActionHandlersTest {
    @Test
    void needsNpc_shouldBeFalse_onlyForAdminCommandsAndTheBoard() {
        assertThat(new AdminCommandLinkHandler().needsNpc()).isFalse();
        assertThat(new OpenBoardPageHandler().needsNpc()).isFalse();
        assertThat(new OpenTalkHandler().needsNpc()).isTrue();
        assertThat(new OpenShopHandler(mock(Shops.class)).needsNpc()).isTrue();
        assertThat(new OpenMultisellHandler(mock(Multisells.class)).needsNpc()).isTrue();
        assertThat(new LearnSkillsHandler().needsNpc()).isTrue();
    }

    @Test
    void openShop_shouldDoNothing_whenTheNpcIsNoMerchant() {
        final Player player = mock(Player.class);

        new OpenShopHandler(mock(Shops.class)).follow(player, mock(Npc.class), new OpenShop(1), null);

        verifyNoInteractions(player);
    }

    @Test
    void openShop_shouldShowTheListOfTheMerchant() {
        final Player player = mock(Player.class);
        final Merchant merchant = mock(Merchant.class);

        final Shops shops = mock(Shops.class);

        new OpenShopHandler(shops).follow(player, merchant, new OpenShop(7), null);

        verify(shops).open(merchant, player, 7, ShopTerms.MERCHANT);
    }

    @ParameterizedTest
    @CsvSource({", _bbs_search_item", "Dark Crystal, _bbs_search_item Dark Crystal"})
    void openBoardPage_shouldAddWhatThePlayerTyped(String input, String expected) {
        final Player player = mock(Player.class);
        final CommunityBoardHandler boards = mock(CommunityBoardHandler.class);
        try (MockedStatic<CommunityBoardHandler> handlers = mockStatic(CommunityBoardHandler.class)) {
            handlers.when(CommunityBoardHandler::getInstance).thenReturn(boards);

            new OpenBoardPageHandler().follow(player, null, new OpenBoardPage("_bbs_search_item"), input);
        }

        verify(boards).handleParseCommand(expected, player);
    }

    @Test
    void adminCommand_shouldAskForConfirmation_likeATypedOne() {
        final Player player = mock(Player.class);
        final AdminCommandHandler commands = mock(AdminCommandHandler.class);
        try (MockedStatic<AdminCommandHandler> handlers = mockStatic(AdminCommandHandler.class)) {
            handlers.when(AdminCommandHandler::getInstance).thenReturn(commands);

            new AdminCommandLinkHandler().follow(player, null, new AdminCommand("admin_kick Bob"), "Bob");
        }

        verify(commands).onCommand(player, "admin_kick Bob", true);
    }
}
