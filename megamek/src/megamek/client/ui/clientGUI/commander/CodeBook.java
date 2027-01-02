/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import java.util.ArrayList;
import java.util.List;

import megamek.client.ui.Messages;
import megamek.client.ui.util.KeyCommandBind;

/**
 * Every code and abbreviation the Commander map writes, with what it means, for the Codes window: the badges' order
 * codes and stances, the order stages, the deviation classes, the unit letters and frames, the track marks, the alert
 * priorities, the readout labels, and the Commander's keys as they are bound now. It is built from the same names the
 * map uses, so nothing the map writes is missing from it.
 */
public final class CodeBook {

    /**
     * A code and its meaning.
     *
     * @param code    what the map writes
     * @param meaning what it means
     */
    public record Entry(String code, String meaning) {}

    /**
     * A part of the code book.
     *
     * @param title   its heading
     * @param entries its codes
     */
    public record Section(String title, List<Entry> entries) {}

    /** The readout labels, each with its bundle key under {@code Commander.codes.label.} */
    static final List<String> LABELS = List.of("HEX", "LVL", "UNITS", "FROM", "BRG", "REACH", "THREAT", "TRACK",
          "STATUS", "REASON", "RND", "LOCAL", "ELAPSED", "FACING", "ARMOR", "IS", "HEAT", "MP", "WEAPONS", "CREW",
          "ORDERS", "M");

    private CodeBook() {}

    /** @return the code book, part by part */
    public static List<Section> sections() {
        List<Section> sections = new ArrayList<>();
        List<Entry> orders = new ArrayList<>();
        for (String code : List.of("route", "attack", "fireOnMove", "hold", "formation", "none")) {
            orders.add(new Entry(Messages.getString("Commander.order." + code),
                  Messages.getString("Commander.codes.order." + code)));
        }
        sections.add(section("orders", orders));
        List<Entry> stances = new ArrayList<>();
        for (String behavior : List.of("Engaged", "MoveToContact", "MoveToDestination", "ForcedWithdrawal",
              "NoPathToDestination")) {
            stances.add(new Entry(BotReasons.stanceOf(behavior), Messages.getString("Commander.codes.stance."
                  + behavior)));
        }
        sections.add(section("stances", stances));
        List<Entry> stages = new ArrayList<>();
        for (OrderStatus.Stage stage : OrderStatus.Stage.values()) {
            stages.add(new Entry(stage.badge(), Messages.getString("Commander.codes.stage." + stage.name())));
        }
        sections.add(section("stages", stages));
        List<Entry> deviations = new ArrayList<>();
        for (BotReasons.Deviation deviation : BotReasons.Deviation.values()) {
            if (deviation != BotReasons.Deviation.NONE) {
                deviations.add(new Entry(deviation.displayName().toUpperCase(),
                      Messages.getString("Commander.codes.deviation." + deviation.name())));
            }
        }
        sections.add(section("deviations", deviations));
        List<Entry> units = new ArrayList<>();
        for (String glyph : List.of("M", "P", "V", "I", "BA", "A", "U", "?")) {
            units.add(new Entry(glyph, Messages.getString("Commander.codes.glyph." + glyphKey(glyph))));
        }
        for (CommanderSymbols.Frame frame : CommanderSymbols.Frame.values()) {
            units.add(new Entry(Messages.getString("Commander.codes.frameName." + frame.name()),
                  Messages.getString("Commander.codes.frame." + frame.name())));
        }
        sections.add(section("units", units));
        sections.add(section("tracks", List.of(
              new Entry(Messages.getString("Commander.track.age", 2), Messages.getString("Commander.codes.age")),
              new Entry(Messages.getString("Commander.track.stale"), Messages.getString("Commander.codes.stale")),
              new Entry(Messages.getString("Commander.track.contact", 3),
                    Messages.getString("Commander.codes.contact")))));
        List<Entry> alerts = new ArrayList<>();
        for (CommanderEvents.Priority priority : CommanderEvents.Priority.values()) {
            alerts.add(new Entry(priority.name(), Messages.getString("Commander.codes.priority." + priority.name())));
        }
        sections.add(section("alerts", alerts));
        List<Entry> bands = new ArrayList<>();
        for (WeaponReach.Band band : WeaponReach.Band.values()) {
            bands.add(new Entry(band.label(), Messages.getString("Commander.ranges." + band.name())));
        }
        sections.add(section("bands", bands));
        List<Entry> labels = new ArrayList<>();
        for (String label : LABELS) {
            labels.add(new Entry(label, Messages.getString("Commander.codes.label." + label)));
        }
        sections.add(section("labels", labels));
        List<Entry> keys = new ArrayList<>();
        for (KeyCommandBind bind : KeyCommandBind.values()) {
            if (bind.name().startsWith("COMMANDER_") && !bind.name().matches(".*_\\d$")) {
                keys.add(new Entry(CardCommand.keyText(bind), Messages.getString("KeyBinds.cmdNames." + bind.cmd)
                      .replaceFirst("^Commander: ", "")));
            }
        }
        keys.add(new Entry(Messages.getString("Commander.codes.groupKeys"),
              Messages.getString("Commander.codes.groupKeysMeaning")));
        sections.add(section("keys", keys));
        return sections;
    }

    private static String glyphKey(String glyph) {
        return "?".equals(glyph) ? "unknown" : glyph;
    }

    private static Section section(String key, List<Entry> entries) {
        return new Section(Messages.getString("Commander.codes.section." + key), List.copyOf(entries));
    }
}
