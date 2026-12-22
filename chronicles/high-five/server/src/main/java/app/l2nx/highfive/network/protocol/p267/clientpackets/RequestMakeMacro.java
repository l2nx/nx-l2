/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.Macros;
import java.util.ArrayList;
import java.util.List;

public class RequestMakeMacro extends ClientPacket {
    private Macro macro;
    private int commandsLength = 0;

    private static final int MAX_MACRO_LENGTH = 12;
    private static final int MAX_TEXT = 32;

    @Override
    protected void readImpl() {
        final int id = readInt();
        final String name = readString();
        final String desc = readString();
        final String acronym = readString();
        final int icon = readByte();
        final int count = Math.min(readUnsignedByte(), MAX_MACRO_LENGTH);

        final List<Macro.Step> steps = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            readByte(); // the number of the step, which its place in the list gives
            final int type = readByte(); // 1 = skill, 3 = action, 4 = shortcut
            final int d1 = readInt(); // skill or page number for shortcuts
            final int d2 = readByte();
            final String command = readString();
            commandsLength += command.length();
            steps.add(Macro.Step.builder()
                    .type(MacroType.values()[(type < 1) || (type > 6) ? 0 : type])
                    .first(d1)
                    .second(d2)
                    .text(command)
                    .build());
        }

        macro = Macro.builder()
                .id(id)
                .icon(icon)
                .name(name)
                .description(desc)
                .acronym(acronym)
                .steps(steps)
                .build();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (macro.name().isEmpty()) {
            player.tell(MessageKey.ENTER_THE_NAME_OF_THE_MACRO);
            return;
        }

        if (commandsLength > 255) {
            player.tell(MessageKey.INVALID_MACRO_REFER_TO_THE_HELP_FILE_FOR_INSTRUCTIONS);
            return;
        }

        if (Macros.of(player).size() > 48) {
            player.tell(MessageKey.YOU_MAY_CREATE_UP_TO_48_MACROS);
            return;
        }

        if (Macros.isNameTaken(player, macro.name(), macro.id())) {
            player.tell(MessageKey.ENTER_THE_NAME_OF_THE_MACRO);
            return;
        }

        if ((macro.name().length() > MAX_TEXT) || (macro.acronym().length() > MAX_TEXT)) {
            player.tell(MessageKey.INVALID_MACRO_REFER_TO_THE_HELP_FILE_FOR_INSTRUCTIONS);
            return;
        }

        if (macro.description().length() > MAX_TEXT) {
            player.tell(MessageKey.MACRO_DESCRIPTIONS_MAY_CONTAIN_UP_TO_32_CHARACTERS);
            return;
        }

        Macros.put(player, macro);
    }
}
