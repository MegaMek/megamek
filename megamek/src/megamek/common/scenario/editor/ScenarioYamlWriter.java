/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */
package megamek.common.scenario.editor;

import java.util.Collection;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.representer.Representer;

/**
 * Writes a scenario YAML tree back to text in the layout people use when writing V2 scenario files by hand: maps and
 * lists of maps in block style, short lists of plain values in flow style ({@code at: [8, 16]}), and text with line
 * breaks as a {@code |} block.
 *
 * <p>Jackson can only write one style for the whole file, so the tree is converted to plain maps and lists and
 * written with SnakeYAML, which Jackson's YAML support already uses underneath.</p>
 */
public final class ScenarioYamlWriter {

    private static final ObjectMapper PLAIN_MAPPER = new ObjectMapper();
    private static final int LINE_WIDTH = 120;

    private ScenarioYamlWriter() {}

    /**
     * @param root the scenario tree, as read by Jackson
     *
     * @return the YAML text of the tree
     */
    public static String write(JsonNode root) {
        Object plainTree = PLAIN_MAPPER.convertValue(root, Object.class);
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setIndent(2);
        options.setIndicatorIndent(2);
        options.setIndentWithIndicator(true);
        options.setWidth(LINE_WIDTH);
        options.setSplitLines(false);
        Yaml yaml = new Yaml(new ScenarioRepresenter(options), options);
        return yaml.dump(plainTree);
    }

    /**
     * Picks flow style for lists that hold only plain values, and literal block style for text with line breaks.
     */
    private static final class ScenarioRepresenter extends Representer {

        ScenarioRepresenter(DumperOptions options) {
            super(options);
        }

        @Override
        protected Node representSequence(Tag tag, Iterable<?> sequence, DumperOptions.FlowStyle flowStyle) {
            DumperOptions.FlowStyle style = holdsOnlyPlainValues(sequence)
                  ? DumperOptions.FlowStyle.FLOW
                  : DumperOptions.FlowStyle.BLOCK;
            return super.representSequence(tag, sequence, style);
        }

        @Override
        protected Node representScalar(Tag tag, String value, DumperOptions.ScalarStyle style) {
            boolean isMultiLineText = Tag.STR.equals(tag) && value.contains("\n");
            return super.representScalar(tag, value, isMultiLineText ? DumperOptions.ScalarStyle.LITERAL : style);
        }

        private static boolean holdsOnlyPlainValues(Iterable<?> sequence) {
            for (Object item : sequence) {
                if ((item instanceof Map<?, ?>) || (item instanceof Collection<?>)) {
                    return false;
                }
                if ((item instanceof String text) && text.contains("\n")) {
                    return false;
                }
            }
            return true;
        }
    }
}
