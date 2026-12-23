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
import org.w3c.dom.Element;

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
        for (Element tree : SkillPrices.elements(file, "skillTree")) {
            final int classId = SkillPrices.number(tree, "classId");
            if (tree.hasAttribute("parentClassId")) {
                parents.put(classId, SkillPrices.number(tree, "parentClassId"));
            }
            final Set<Integer> skills = own.computeIfAbsent(classId, _ -> new HashSet<>());
            SkillPrices.elements(tree.getElementsByTagName("skill"))
                    .forEach(skill -> skills.add(SkillPrices.number(skill, "skillId")));
        }
    }

    boolean has(int classId, int skillId) {
        return skills.getOrDefault(classId, Set.of()).contains(skillId);
    }
}
