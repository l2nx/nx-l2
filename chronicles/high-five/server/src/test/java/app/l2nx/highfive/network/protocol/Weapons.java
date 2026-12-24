/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;

/** Item data where every template is a one-handed sword. */
public final class Weapons {
    public static final ItemData ONE = data();

    private Weapons() {}

    private static ItemData data() {
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(anyInt())).thenAnswer(call -> {
            final ItemTemplate sword = mock(ItemTemplate.class);
            when(sword.getDisplayId()).thenReturn(call.getArgument(0));
            when(sword.getType2()).thenReturn(ItemTemplate.TYPE2_WEAPON);
            when(sword.getBodyPart()).thenReturn(BodyPart.R_HAND);
            return sword;
        });
        return data;
    }
}
