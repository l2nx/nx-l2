/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ServerTextsTest {
    private final TextFiles files = mock(TextFiles.class);
    private final ItemData items = mock(ItemData.class);
    private final ServerTexts texts = new ServerTexts(files, items, mock(NpcData.class), mock(SkillData.class));

    @Test
    void text_shouldPutEachParameterInItsPlace() {
        when(items.getTemplate(57)).thenReturn(new EtcItem(new StatSet(Map.of("item_id", 57, "name", "Adena"))));

        assertThat(text(
                        "$s2 x $s1, $s3",
                        new MessageParam.ItemTemplate(57),
                        new MessageParam.Numeric(1_000_000),
                        new MessageParam.PlayerName("Bob")))
                .isEqualTo("1000000 x Adena, Bob");
    }

    @Test
    void text_shouldNotReadAParameterInAName() {
        assertThat(text("$s1 and $s2", new MessageParam.PlayerName("$s2$1"), new MessageParam.PlayerName("Bob")))
                .isEqualTo("$s2$1 and Bob");
    }

    @Test
    void text_shouldKeepAnApostrophe() {
        assertThat(text("You can't use $s1. У в'язниці.", new MessageParam.Text("it")))
                .isEqualTo("You can't use it. У в'язниці.");
    }

    @Test
    void text_shouldTranslateANameOfOurs() {
        when(files.template("server", "NEXT_RESTART_AT", "ru")).thenReturn("Гонка");

        assertThat(text("$s1: старт", new MessageParam.OwnText(ServerText.NEXT_RESTART_AT)))
                .isEqualTo("Гонка: старт");
    }

    private String text(String template, MessageParam... params) {
        when(files.template("server", "CANNOT_USE_ITEM", "ru")).thenReturn(template);
        return texts.text(ServerText.CANNOT_USE_ITEM, List.of(params), "ru");
    }
}
