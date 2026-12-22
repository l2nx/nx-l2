/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.holders.npc.FakePlayerHolder;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class FakePlayerDataTest {

    @Nested
    class Load {

        @Test
        void load_shouldFindAFakePlayer_whateverTheCaseOfItsName() {
            final FakePlayerData data = new FakePlayerData();

            data.load(List.of(fakePlayer("Alice", true), fakePlayer("Bob", false)));

            assertThat(data.getProperName("aLICE")).isEqualTo("Alice");
            assertThat(data.isTalkable("alice")).isTrue();
            assertThat(data.isTalkable("bob")).isFalse();
            assertThat(data.getProperName("carol")).isNull();
        }
    }

    private static NpcTemplate fakePlayer(String name, boolean talkable) {
        final FakePlayerHolder info = mock(FakePlayerHolder.class);
        when(info.isTalkable()).thenReturn(talkable);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.isFakePlayer()).thenReturn(true);
        when(template.getName()).thenReturn(name);
        when(template.getFakePlayerInfo()).thenReturn(info);
        return template;
    }
}
