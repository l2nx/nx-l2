/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.TextKey;

/**
 * The parameters of a message or a text, added one after another.
 *
 * @param <B> the builder itself
 */
public interface ParamSteps<B> {
    B param(MessageParam param);

    default B text(String text) {
        return param(new MessageParam.Text(text));
    }

    default B text(TextKey key) {
        return param(new MessageParam.OwnText(key));
    }

    default B number(long number) {
        return param(new MessageParam.Numeric(number));
    }

    default B player(String name) {
        return param(new MessageParam.PlayerName(name));
    }

    default B npc(int templateId) {
        return param(new MessageParam.NpcTemplate(templateId));
    }

    default B item(int templateId) {
        return param(new MessageParam.ItemTemplate(templateId));
    }

    default B skill(int id, int level) {
        return param(new MessageParam.Skill(id, level));
    }

    default B residence(int id) {
        return param(new MessageParam.Residence(id));
    }

    default B instance(int templateId) {
        return param(new MessageParam.Instance(templateId));
    }

    default B place(int x, int y, int z) {
        return param(new MessageParam.Place(x, y, z));
    }

    default B element(int id) {
        return param(new MessageParam.Element(id));
    }

    default B clientString(int id) {
        return param(new MessageParam.ClientString(id));
    }
}
