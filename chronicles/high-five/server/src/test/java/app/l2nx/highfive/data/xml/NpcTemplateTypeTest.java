/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.instance.BabyPet;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.EffectPoint;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.actor.instance.TerritoryStructure;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import java.io.File;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class NpcTemplateTypeTest {
    /** Built by the skill effect, quest or event that owns them, never by a spawn. */
    private static final Set<Class<? extends Creature>> BUILT_BY_THEIR_OWNER = Set.of(
            Servitor.class, Pet.class, BabyPet.class, Decoy.class, EffectPoint.class, TamedBeast.class, UCTower.class);

    private final TreeMap<Integer, String> types = new TreeMap<>();
    private final Set<Integer> structuresThatTalk = new TreeSet<>();

    @Test
    void type_shouldNameAClassASpawnOrItsOwnerBuilds_forEveryTemplateOfTheDatapack() {
        final Set<String> ownerBuilt =
                BUILT_BY_THEIR_OWNER.stream().map(Class::getSimpleName).collect(Collectors.toSet());

        readTemplates();
        final Set<String> read = Set.copyOf(types.values());
        types.values().removeIf(type -> ownerBuilt.contains(type) || isBuiltByASpawn(type));

        assertThat(types).as("npc id and unknown type").isEmpty();
        assertThat(read).as("types of the datapack").containsAll(ownerBuilt);
    }

    /** Who defends it clicks it as anything else of the own side. */
    @Test
    void structureOfATerritory_shouldOpenNoPage() {
        readTemplates();

        assertThat(types).containsValue(TerritoryStructure.class.getSimpleName());
        assertThat(structuresThatTalk).as("npc id").isEmpty();
    }

    private void readTemplates() {
        new IXmlReader() {
            @Override
            public void load() {
                parseDatapackDirectory("data/stats/npcs", true);
            }

            @Override
            public void parseDocument(Document document, File file) {
                final NodeList npcs = document.getElementsByTagName("npc");
                for (int i = 0; i < npcs.getLength(); i++) {
                    final Element npc = (Element) npcs.item(i);
                    if (npc.hasAttribute("id") && npc.hasAttribute("type")) {
                        types.put(Integer.valueOf(npc.getAttribute("id")), npc.getAttribute("type"));
                        if (npc.getAttribute("type").equals(TerritoryStructure.class.getSimpleName()) && talks(npc)) {
                            structuresThatTalk.add(Integer.valueOf(npc.getAttribute("id")));
                        }
                    }
                }
            }
        }.load();
    }

    private static boolean talks(Element npc) {
        final Element status = (Element) npc.getElementsByTagName("status").item(0);
        return (status == null) || !status.getAttribute("talkable").equals("false");
    }

    // The lookup of Spawn.
    private static boolean isBuiltByASpawn(String type) {
        try {
            Class.forName("app.l2nx.highfive.entity.actor.instance." + type, false, Npc.class.getClassLoader())
                    .asSubclass(Npc.class)
                    .getConstructor(NpcTemplate.class);
            return true;
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }
}
