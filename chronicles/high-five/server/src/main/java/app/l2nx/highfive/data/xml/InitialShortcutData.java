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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Manages initial shortcut and macro configurations for new player characters.<br>
 * Loads configuration data from XML files and provides shortcuts based on player class.
 * <ul>
 * <li>Class-specific shortcut configurations for different player classes.</li>
 * <li>Global shortcut settings available to all players.</li>
 * <li>Macro preset definitions with commands and parameters.</li>
 * <li>Automatic shortcut registration for skills, items, and macros.</li>
 * </ul>
 * @author Zoey76, Mobius
 */
@Slf4j
public class InitialShortcutData implements IXmlReader {

    // Shortcut Data Storage.
    private Map<PlayerClass, List<Shortcut>> initialShortcutData = Map.of();
    private List<Shortcut> initialGlobalShortcutList = List.of();
    private Map<PlayerClass, List<Shortcut>> loadingShortcutData;
    private List<Shortcut> loadingGlobalShortcutList;

    // Macro Configuration.
    private Map<Integer, Macro> macroPresets = Map.of();
    private Map<Integer, Macro> loadingMacroPresets;

    protected InitialShortcutData() {
        load();
    }

    @Override
    public void load() {
        loadingShortcutData = new EnumMap<>(PlayerClass.class);
        loadingGlobalShortcutList = new ArrayList<>();
        loadingMacroPresets = new HashMap<>();

        parseDatapackFile("data/stats/players/initialShortcuts.xml");
        initialShortcutData = Collections.unmodifiableMap(loadingShortcutData);
        initialGlobalShortcutList = List.copyOf(loadingGlobalShortcutList);
        macroPresets = Map.copyOf(loadingMacroPresets);
        loadingShortcutData = null;
        loadingGlobalShortcutList = null;
        loadingMacroPresets = null;

        log.info("Loaded {} initial global shortcut data.", initialGlobalShortcutList.size());
        log.info("Loaded {} initial shortcut data.", initialShortcutData.size());
        log.info("Loaded {} macro presets.", macroPresets.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node node = document.getFirstChild(); node != null; node = node.getNextSibling()) {
            if ("list".equals(node.getNodeName())) {
                for (Node dataNode = node.getFirstChild(); dataNode != null; dataNode = dataNode.getNextSibling()) {
                    switch (dataNode.getNodeName()) {
                        case "shortcuts": {
                            NamedNodeMap attributes = dataNode.getAttributes();
                            final Node classIdNode = attributes.getNamedItem("classId");
                            final List<Shortcut> shortcutList = new ArrayList<>();

                            for (Node childNode = dataNode.getFirstChild();
                                    childNode != null;
                                    childNode = childNode.getNextSibling()) {
                                if ("page".equals(childNode.getNodeName())) {
                                    attributes = childNode.getAttributes();
                                    final int pageId = parseInteger(attributes, "pageId");
                                    for (Node slotNode = childNode.getFirstChild();
                                            slotNode != null;
                                            slotNode = slotNode.getNextSibling()) {
                                        if ("slot".equals(slotNode.getNodeName())) {
                                            final NamedNodeMap slotAttributes = slotNode.getAttributes();
                                            final int slotId = parseInteger(slotAttributes, "slotId");
                                            final ShortcutType shortcutType =
                                                    parseEnum(slotAttributes, ShortcutType.class, "shortcutType");
                                            final int shortcutId = parseInteger(slotAttributes, "shortcutId");
                                            final int shortcutLevel = parseInteger(slotAttributes, "shortcutLevel", 0);
                                            shortcutList.add(new Shortcut(
                                                    slotId, pageId, shortcutType, shortcutId, shortcutLevel, 0));
                                        }
                                    }
                                }
                            }

                            if (classIdNode != null) {
                                loadingShortcutData.put(
                                        PlayerClass.getPlayerClass(Integer.parseInt(classIdNode.getNodeValue())),
                                        List.copyOf(shortcutList));
                            } else {
                                loadingGlobalShortcutList.addAll(shortcutList);
                            }
                            break;
                        }
                        case "macros": {
                            for (Node childNode = dataNode.getFirstChild();
                                    childNode != null;
                                    childNode = childNode.getNextSibling()) {
                                if ("macro".equals(childNode.getNodeName())) {
                                    NamedNodeMap attributes = childNode.getAttributes();
                                    if (!parseBoolean(attributes, "enabled", true)) {
                                        continue;
                                    }

                                    final int macroId = parseInteger(attributes, "macroId");
                                    final int icon = parseInteger(attributes, "icon");
                                    final String name = parseString(attributes, "name");
                                    final String description = parseString(attributes, "description");
                                    final String acronym = parseString(attributes, "acronym");
                                    final List<Macro.Step> steps = new ArrayList<>(1);

                                    for (Node commandNode = childNode.getFirstChild();
                                            commandNode != null;
                                            commandNode = commandNode.getNextSibling()) {
                                        if ("command".equals(commandNode.getNodeName())) {
                                            attributes = commandNode.getAttributes();
                                            final MacroType type = parseEnum(attributes, MacroType.class, "type");
                                            int parameterOne = 0;
                                            int parameterTwo = 0;
                                            final String commandText = commandNode.getTextContent();

                                            switch (type) {
                                                case SKILL: {
                                                    parameterOne = parseInteger(attributes, "skillId"); // Skill ID.
                                                    parameterTwo =
                                                            parseInteger(attributes, "skillLevel", 0); // Skill level.
                                                    break;
                                                }
                                                case ACTION: {
                                                    parameterOne = parseInteger(
                                                            attributes, "actionId"); // Not handled by client.
                                                    break;
                                                }
                                                case TEXT: {
                                                    // Text commands have no numeric parameters.
                                                    break;
                                                }
                                                case SHORTCUT: {
                                                    parameterOne = parseInteger(attributes, "page"); // Page.
                                                    parameterTwo = parseInteger(attributes, "slot", 0); // Slot.
                                                    break;
                                                }
                                                case ITEM: {
                                                    parameterOne = parseInteger(
                                                            attributes, "itemId"); // Not handled by client.
                                                    break;
                                                }
                                                case DELAY: {
                                                    parameterOne =
                                                            parseInteger(attributes, "delay"); // Delay in seconds.
                                                    break;
                                                }
                                            }

                                            steps.add(Macro.Step.builder()
                                                    .type(type)
                                                    .first(parameterOne)
                                                    .second(parameterTwo)
                                                    .text(commandText)
                                                    .build());
                                        }
                                    }

                                    loadingMacroPresets.put(
                                            macroId,
                                            Macro.builder()
                                                    .id(macroId)
                                                    .icon(icon)
                                                    .name(name)
                                                    .description(description)
                                                    .acronym(acronym)
                                                    .steps(steps)
                                                    .build());
                                }
                            }
                            break;
                        }
                    }
                }
            }
        }
    }

    /**
     * Registers all available shortcuts for the specified player including global and class-specific shortcuts.<br>
     * Validates item availability, skill knowledge, and macro definitions before registration.
     * @param player the {@link Player} for whom to register the shortcuts.
     */
    public void registerAllShortcuts(Player player) {
        if (player == null) {
            return;
        }

        // Register global shortcuts.
        for (Shortcut shortcut : initialGlobalShortcutList) {
            int shortcutId = shortcut.getId();
            switch (shortcut.getType()) {
                case ITEM: {
                    final Item item = player.getInventory().getItemByItemId(shortcutId);
                    if (item == null) {
                        continue;
                    }

                    shortcutId = item.getObjectId();
                    break;
                }
                case SKILL: {
                    if (player.getKnownSkill(shortcutId) == null) {
                        continue;
                    }
                    break;
                }
                case MACRO: {
                    final Macro macro = macroPresets.get(shortcutId);
                    if (macro == null) {
                        continue;
                    }

                    Macros.put(player, macro);
                    break;
                }
            }

            // Register shortcut.
            final Shortcut newShortcut = new Shortcut(
                    shortcut.getSlot(),
                    shortcut.getPage(),
                    shortcut.getType(),
                    shortcutId,
                    shortcut.getLevel(),
                    shortcut.getCharacterType());
            player.getPort().emit(ShortcutShown.of(newShortcut));
            player.registerShortcut(newShortcut);
        }

        // Register class specific shortcuts.
        if (initialShortcutData.containsKey(player.getPlayerClass())) {
            for (Shortcut shortcut : initialShortcutData.get(player.getPlayerClass())) {
                int shortcutId = shortcut.getId();
                switch (shortcut.getType()) {
                    case ITEM: {
                        final Item item = player.getInventory().getItemByItemId(shortcutId);
                        if (item == null) {
                            continue;
                        }

                        shortcutId = item.getObjectId();
                        break;
                    }
                    case SKILL: {
                        if (player.getKnownSkill(shortcut.getId()) == null) {
                            continue;
                        }
                        break;
                    }
                    case MACRO: {
                        final Macro macro = macroPresets.get(shortcutId);
                        if (macro == null) {
                            continue;
                        }

                        Macros.put(player, macro);
                        break;
                    }
                }

                // Register shortcut.
                final Shortcut newShortcut = new Shortcut(
                        shortcut.getSlot(),
                        shortcut.getPage(),
                        shortcut.getType(),
                        shortcutId,
                        shortcut.getLevel(),
                        shortcut.getCharacterType());
                player.getPort().emit(ShortcutShown.of(newShortcut));
                player.registerShortcut(newShortcut);
            }
        }
    }

    public static InitialShortcutData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final InitialShortcutData INSTANCE = new InitialShortcutData();
    }
}
