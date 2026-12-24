/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.html.DialogAction.AdminCommand;
import app.l2nx.highfive.html.DialogAction.LearnSkills;
import app.l2nx.highfive.html.DialogAction.ListPremiumItems;
import app.l2nx.highfive.html.DialogAction.ListQuests;
import app.l2nx.highfive.html.DialogAction.OpenBoardPage;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogAction.OpenPage;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogAction.OpenTalk;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogAction.Unparsed;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class DialogLinksTest {
    static Stream<Arguments> links() {
        return Stream.of(
                Arguments.of("npc_268435456_Script", new ListQuests()),
                Arguments.of("Script Q00001_LettersOfLove", new TalkToScript("Q00001_LettersOfLove")),
                Arguments.of(
                        "npc_7_Script Q00001_LettersOfLove 30048-06.html",
                        DialogAction.FollowScriptLink.builder()
                                .script("Q00001_LettersOfLove")
                                .event("30048-06.html")
                                .build()),
                Arguments.of(
                        "Script Kamaloka  enter 3",
                        DialogAction.FollowScriptLink.builder()
                                .script("Kamaloka")
                                .event("enter 3")
                                .build()),
                Arguments.of("npc_7_Chat", new OpenTalk(0)),
                Arguments.of("npc_7_chat 12", new OpenTalk(12)),
                Arguments.of("link common/crafting_01.htm", new OpenPage("common/crafting_01.htm")),
                Arguments.of("npc_7_Link common/crafting_01.htm", new OpenPage("common/crafting_01.htm")),
                Arguments.of("npc_7_Buy 382", new OpenShop(382)),
                Arguments.of("npc_7_multisell 2010", new OpenMultisell(2010, false)),
                Arguments.of("npc_7_exc_multisell 90002004", new OpenMultisell(90002004, true)),
                Arguments.of("npc_7_ReceivePremium", new ListPremiumItems()),
                Arguments.of("npc_7_SkillList", new LearnSkills(null)),
                Arguments.of("npc_7_SkillList 88", new LearnSkills(PlayerClass.getPlayerClass(88))),
                Arguments.of("_bbsclan_clanlist;2", new OpenBoardPage("_bbsclan_clanlist;2")),
                Arguments.of("_bbs_search_item ", new OpenBoardPage("_bbs_search_item")),
                Arguments.of("admin_kick ", new AdminCommand("admin_kick ")),
                Arguments.of("admin_move_to 1 2 3", new AdminCommand("admin_move_to 1 2 3")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("links")
    void parse_shouldNameWhatTheLinkDoes(String link, DialogAction expected) {
        assertThat(DialogLinks.parse(link)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(
            strings = {
                "",
                " ",
                "npc_",
                "npc_7_",
                "npc_7_Buy",
                "Buy x",
                "multisell 99999999999",
                "Chat 1 2",
                "SkillList 9999",
                "SkillList x",
                "TerritoryStatus"
            })
    void parse_shouldKeepTheText_whenItDoesNotUnderstandTheLink(String link) {
        assertThat(DialogLinks.parse(link)).isEqualTo(new Unparsed(link));
    }
}
