/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Which skills belong to a class by the skill trees of the datapack: its own and those of the classes before it. */
record ClassTrees(Map<Integer, Set<Integer>> skills) {
    static ClassTrees read(Path gameDistribution) throws IOException {
        final Map<Integer, Set<Integer>> own = new HashMap<>();
        final Map<Integer, Integer> parents = new HashMap<>();
        for (String folder : List.of("StartingClass", "1stClass", "2ndClass", "3rdClass")) {
            try (var files = Files.list(gameDistribution.resolve("data/stats/players/skillTrees/" + folder))) {
                for (Path file : files.toList()) {
                    readTree(file, own, parents);
                }
            }
        }
        final Map<Integer, Set<Integer>> all = new HashMap<>();
        own.keySet().forEach(classId -> {
            final Set<Integer> skills = new HashSet<>();
            for (Integer line = classId; line != null; line = parents.get(line)) {
                skills.addAll(own.get(line));
            }
            all.put(classId, skills);
        });
        return new ClassTrees(all);
    }

    private static void readTree(Path file, Map<Integer, Set<Integer>> own, Map<Integer, Integer> parents)
            throws IOException {
        try {
            final NodeList trees = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(file.toFile())
                    .getElementsByTagName("skillTree");
            for (int i = 0; i < trees.getLength(); i++) {
                final Element tree = (Element) trees.item(i);
                final int classId = Integer.parseInt(tree.getAttribute("classId"));
                if (tree.hasAttribute("parentClassId")) {
                    parents.put(classId, Integer.parseInt(tree.getAttribute("parentClassId")));
                }
                final Set<Integer> skills = own.computeIfAbsent(classId, _ -> new HashSet<>());
                final NodeList nodes = tree.getElementsByTagName("skill");
                for (int k = 0; k < nodes.getLength(); k++) {
                    skills.add(Integer.parseInt(((Element) nodes.item(k)).getAttribute("skillId")));
                }
            }
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Cannot read " + file, e);
        }
    }

    boolean has(int classId, int skillId) {
        return skills.getOrDefault(classId, Set.of()).contains(skillId);
    }
}
