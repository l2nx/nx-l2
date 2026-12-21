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

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.ClassInfoHolder;
import java.io.File;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;

/**
 * Loads and manages the list of player classes and their associated information.
 * @author Zoey76, Mobius
 */
@Slf4j
public class ClassListData implements IXmlReader {

    @Getter
    private Map<PlayerClass, ClassInfoHolder> classList = Map.of();

    private Map<PlayerClass, ClassInfoHolder> loadingClassList;

    protected ClassListData() {
        load();
    }

    @Override
    public void load() {
        loadingClassList = new EnumMap<>(PlayerClass.class);
        parseDatapackFile("data/stats/players/classList.xml");
        classList = Collections.unmodifiableMap(loadingClassList);
        loadingClassList = null;
        log.info("Loaded {} class data.", classList.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "class", classNode -> {
                    final NamedNodeMap attrs = classNode.getAttributes();
                    final PlayerClass playerClass = PlayerClass.getPlayerClass(parseInteger(attrs, "classId"));
                    final PlayerClass parentPlayerClass = parseInteger(attrs, "parentClassId", -1) > 0
                            ? PlayerClass.getPlayerClass(parseInteger(attrs, "parentClassId"))
                            : null;
                    final String className = parseString(attrs, "name");
                    loadingClassList.put(
                            playerClass,
                            ClassInfoHolder.builder()
                                    .playerClass(playerClass)
                                    .parentClass(parentPlayerClass)
                                    .className(className)
                                    .build());
                }));
    }

    /**
     * Gets the class information for a specific {@link PlayerClass}.
     * @param playerClass the class identifier as a {@link PlayerClass} enum value
     * @return the {@link ClassInfoHolder} containing information about the specified class, or {@code null} if the class is not found
     */
    public ClassInfoHolder getClass(PlayerClass playerClass) {
        return classList.get(playerClass);
    }

    /**
     * Gets the class information for a specific class ID.
     * @param classId the numeric identifier of the class
     * @return the {@link ClassInfoHolder} containing information about the specified class, or {@code null} if the class ID is invalid or not found
     */
    public ClassInfoHolder getClass(int classId) {
        final PlayerClass id = PlayerClass.getPlayerClass(classId);
        return (id != null) ? classList.get(id) : null;
    }

    public static ClassListData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ClassListData INSTANCE = new ClassListData();
    }
}
