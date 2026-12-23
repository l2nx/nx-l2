/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Read as text, without the tables of a server: "pet 5745" and "servitor Buff1" for each skill some summon has. */
final class SummonSkillsOfTheDatapack {
    private static final Path DATA = Path.of("../datapack/data");
    private static final Set<String> KINDS = Set.of("Pet", "BabyPet", "Servitor");

    private SummonSkillsOfTheDatapack() {}

    static Set<String> read() throws Exception {
        final Set<String> had = new HashSet<>();
        final Set<String> pets = new HashSet<>();
        for (Path file : filesIn("stats/pets")) {
            each(file, "pet", pet -> pets.add(pet.getAttribute("id")));
            each(file, "skill", skill -> had.add("pet " + skill.getAttribute("skillId")));
        }
        for (Path file : filesIn("stats/npcs")) {
            each(file, "npc", npc -> {
                if (KINDS.contains(npc.getAttribute("type"))) {
                    skills(npc).stream()
                            .filter(skill -> skill.hasAttribute("name"))
                            .forEach(skill -> had.add(kind(npc.getAttribute("id"), pets) + skill.getAttribute("name")));
                }
            });
        }
        each(
                DATA.resolve("PetSkillData.xml"),
                "skill",
                skill -> had.add(kind(skill.getAttribute("npcId"), pets) + skill.getAttribute("skillId")));
        return had;
    }

    /** The type in the file of the NPCs does not tell: most servitors are pets there. */
    private static String kind(String npc, Set<String> pets) {
        return pets.contains(npc) ? "pet " : "servitor ";
    }

    private static List<Path> filesIn(String folder) throws IOException {
        try (Stream<Path> files = Files.list(DATA.resolve(folder))) {
            return files.filter(path -> path.toString().endsWith(".xml")).toList();
        }
    }

    private static List<Element> skills(Element parent) {
        final NodeList found = parent.getElementsByTagName("skill");
        return Stream.iterate(0, i -> i < found.getLength(), i -> i + 1)
                .map(i -> (Element) found.item(i))
                .toList();
    }

    private static void each(Path file, String tag, Consumer<Element> action) throws Exception {
        final NodeList found = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(file.toFile())
                .getElementsByTagName(tag);
        for (int i = 0; i < found.getLength(); i++) {
            action.accept((Element) found.item(i));
        }
    }
}
