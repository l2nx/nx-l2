/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.view.MacroDeleted;
import app.l2nx.highfive.shortcut.view.MacroShown;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import app.l2nx.protocol.game.p557.wire.Macro;
import app.l2nx.protocol.game.p557.wire.SMacroList;
import app.l2nx.protocol.game.p557.wire.SShortcutInit;
import app.l2nx.protocol.game.p557.wire.SShortcutRegister;
import app.l2nx.protocol.game.p557.wire.Shortcut;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ShortcutMappers implements P557Table {
    private final SkillData skills;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                                ShortcutsShown.class,
                                event -> new SShortcutInit(event.shortcuts().stream()
                                        .map(this::shortcut)
                                        .toList()))
                        .sizeHint(1_024),
                shared(ShortcutShown.class, event -> new SShortcutRegister(shortcut(event.shortcut()))),
                shared(MacroDeleted.class, event -> new SMacroList.Deleted(event.macroId())),
                shared(MacroShown.class, event -> new SMacroList.Entry(event.count(), macro(event.macro()))));
    }

    private static Macro macro(app.l2nx.highfive.shortcut.Macro shown) {
        if (shown == null) {
            return null;
        }
        return Macro.builder()
                .id(shown.id())
                .name(shown.name())
                .description(shown.description())
                .acronym(shown.acronym())
                .icon(shown.icon())
                .steps(shown.steps().stream()
                        .map(step -> Macro.Step.builder()
                                .type(step.type().ordinal())
                                .first(step.first())
                                .second(step.second())
                                .text(step.text())
                                .build())
                        .toList())
                .build();
    }

    private Shortcut shortcut(ShownShortcut shown) {
        final Shortcut.ShortcutBuilder shortcut = Shortcut.builder()
                .kind(kind(shown))
                .position(shown.position())
                .id(shown.id())
                .reuseGroup(shown.reuseGroup() == null ? Shortcut.NO_REUSE_GROUP : shown.reuseGroup())
                .ofSummon(shown.ofSummon());
        if (shown.type() == ShortcutType.SKILL) {
            final P557SkillLevel level = P557SkillLevel.of(shown.id(), shown.level(), skills);
            shortcut.level(level.level()).subLevel(level.subLevel());
        }
        return shortcut.build();
    }

    private static Shortcut.Kind kind(ShownShortcut shown) {
        return switch (shown.type()) {
            case NONE -> Shortcut.Kind.NONE;
            case ITEM -> Shortcut.Kind.ITEM;
            case SKILL -> Shortcut.Kind.SKILL;
            case ACTION -> Shortcut.Kind.ACTION;
            case MACRO -> Shortcut.Kind.MACRO;
            case RECIPE -> Shortcut.Kind.RECIPE;
            case BOOKMARK -> Shortcut.Kind.BOOKMARK;
        };
    }
}
