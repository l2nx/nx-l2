/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.Macros;
import org.springframework.stereotype.Component;

@Component
class SaveMacroHandler implements ContextCommandHandler<Player, SaveMacro> {
    private static final int MAX_MACROS = 48;
    private static final int MAX_TEXT = 32;
    /** Of the texts of all steps together. */
    private static final int MAX_STEPS_TEXT = 255;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SaveMacro command) {
        final MessageKey refusal = refusalOf(player, command.macro());
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        Macros.put(player, command.macro());
    }

    /** @return {@code null} when the macro can be saved */
    private static MessageKey refusalOf(Player player, Macro macro) {
        if (macro.name().isEmpty() || Macros.isNameTaken(player, macro.name(), macro.id())) {
            return MessageKey.ENTER_THE_NAME_OF_THE_MACRO;
        }
        if ((macro.name().length() > MAX_TEXT)
                || (macro.acronym().length() > MAX_TEXT)
                || (macro.steps().stream()
                                .mapToInt(step -> step.text().length())
                                .sum()
                        > MAX_STEPS_TEXT)) {
            return MessageKey.INVALID_MACRO_REFER_TO_THE_HELP_FILE_FOR_INSTRUCTIONS;
        }
        if (macro.description().length() > MAX_TEXT) {
            return MessageKey.MACRO_DESCRIPTIONS_MAY_CONTAIN_UP_TO_32_CHARACTERS;
        }
        final boolean added = !Macros.of(player).containsKey(macro.id());
        return (added && (Macros.of(player).size() >= MAX_MACROS)) ? MessageKey.YOU_MAY_CREATE_UP_TO_48_MACROS : null;
    }
}
