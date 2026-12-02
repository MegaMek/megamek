/*
 * Copyright (C) 2000-2005 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2005-2025 The MegaMek Team. All Rights Reserved.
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

package megamek.common.verifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringTokenizer;

import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;
import jakarta.xml.bind.annotation.adapters.XmlAdapter;
import jakarta.xml.bind.annotation.adapters.XmlJavaTypeAdapter;

/**
 * @author Reinhard Vicinus
 */
public class TestXMLOption implements TestEntityOption {

    @XmlElement(name = "ceilWeight")
    private WeightCeiling weightCeiling = new WeightCeiling();

    @XmlElement
    private double maxOverweight = 0.25;

    @XmlElement
    private boolean showOverweighted = true;

    @XmlElement
    private double minUnderweight = 1.0;

    @XmlElement
    private boolean showUnderweighted = false;

    @XmlElement(name = "ignoreFailedEquipment")
    @XmlJavaTypeAdapter(CSVAdapter.class)
    private List<String> ignoreFailedEquip = new ArrayList<>();

    @XmlElement
    private boolean skip = false;

    @XmlElement(name = "showCorrectArmorPlacement")
    private boolean showCorrectArmor = true;

    @XmlElement(name = "showCorrectCriticalAllocation")
    private boolean showCorrectCritical = true;

    @XmlElement
    private boolean showFailedEquip = true;

    @XmlElement(name = "showIncorrectIntroYear")
    private boolean showIncorrectIntroYear = true;

    @XmlElement(name = "introYearMargin")
    private int introYearMargin = 5;

    @XmlElement
    private int targCompCrits = 0;

    @XmlElement
    private int printSize = 70;

    public TestXMLOption() {
    }

    @Override
    public Ceil getWeightCeilingEngine() {
        return weightCeiling.engine;
    }

    @Override
    public Ceil getWeightCeilingStructure() {
        return weightCeiling.structure;
    }

    @Override
    public Ceil getWeightCeilingArmor() {
        return weightCeiling.armor;
    }

    @Override
    public Ceil getWeightCeilingControls() {
        return weightCeiling.controls;
    }

    @Override
    public Ceil getWeightCeilingWeapons() {
        return weightCeiling.weapons;
    }

    @Override
    public Ceil getWeightCeilingTargComp() {
        return weightCeiling.targComp;
    }

    @Override
    public Ceil getWeightCeilingGyro() {
        return weightCeiling.gyro;
    }

    @Override
    public Ceil getWeightCeilingTurret() {
        return weightCeiling.turret;
    }

    @Override
    public Ceil getWeightCeilingLifting() {
        return weightCeiling.lifting;
    }

    @Override
    public Ceil getWeightCeilingPowerAmp() {
        return weightCeiling.powerAmp;
    }

    @Override
    public double getMaxOverweight() {
        return maxOverweight;
    }

    @Override
    public boolean showOverweightedEntity() {
        return showOverweighted;
    }

    @Override
    public boolean showUnderweightEntity() {
        return showUnderweighted;
    }

    @Override
    public double getMinUnderweight() {
        return minUnderweight;
    }

    @Override
    public boolean ignoreFailedEquip(String name) {
        for (String s : ignoreFailedEquip) {
            if (s.equals(name)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean skip() {
        return skip;
    }

    @Override
    public boolean showCorrectArmor() {
        return showCorrectArmor;
    }

    @Override
    public boolean showCorrectCritical() {
        return showCorrectCritical;
    }

    @Override
    public boolean showFailedEquip() {
        return showFailedEquip;
    }

    @Override
    public boolean showIncorrectIntroYear() {
        return showIncorrectIntroYear;
    }

    @Override
    public int getIntroYearMargin() {
        return introYearMargin;
    }

    @Override
    public int getTargetingComputerCrits() {
        return targCompCrits;
    }

    @Override
    public int getPrintSize() {
        return printSize;
    }

    /**
     * Replaces any weight ceiling that could not be read from the XML configuration (and is therefore
     * {@code null}) with its default value, so that a hand-edited or damaged configuration file cannot cause
     * crashes when unit weights are calculated.
     *
     * @return the XML tag names of the weight ceilings that were restored to their defaults; empty if all were valid
     */
    public List<String> restoreInvalidWeightCeilings() {
        if (weightCeiling == null) {
            weightCeiling = new WeightCeiling();
            return List.of("ceilWeight");
        }
        return weightCeiling.restoreInvalidValues();
    }

    public String printIgnoredFailedEquip() {
        System.out.println("--->printIgnoredFailedEquip");
        StringBuilder sb = new StringBuilder();
        for (String s : ignoreFailedEquip) {
            sb.append("  ").append(s).append("\n");
        }
        return sb.toString();
    }

    public String printOptions() {
        return "Skip: " + skip() + "\n" + "Show Overweighted Entity: "
              + showOverweightedEntity() + "\n" + "Max Overweight: "
              + getMaxOverweight() + "\n"
              + "Show Underweight Entity: " + showUnderweightEntity()
              + "\n" + "Min Underweight: "
              + getMinUnderweight() + "\n"
              + "Show bad Armor Placement: " + showCorrectArmor() + "\n"
              + "Show bad Critical Allocation: " + showCorrectCritical()
              + "\n" + "Show Failed to Load Equipment: " + showFailedEquip()
              + "\n" + "Show Incorrect Intro Year: " + showIncorrectIntroYear()
              + "\n" + "Margin of error for Intro Year: " + getIntroYearMargin()
              + "\n" + "Weight Ceiling Engine: "
              + 1 / getWeightCeilingEngine().multiplier + "\n"
              + "Weight Ceiling Structure: "
              + 1 / getWeightCeilingStructure().multiplier + "\n"
              + "Weight Ceiling Armor: "
              + 1 / getWeightCeilingArmor().multiplier + "\n"
              + "Weight Ceiling Controls: "
              + 1 / getWeightCeilingControls().multiplier + "\n"
              + "Weight Ceiling Weapons: "
              + 1 / getWeightCeilingWeapons().multiplier + "\n"
              + "Weight Ceiling TargComp: "
              + 1 / getWeightCeilingTargComp().multiplier + "\n"
              + "Weight Ceiling Gyro: "
              + 1 / getWeightCeilingGyro().multiplier + "\n"
              + "Weight Ceiling Turret: "
              + 1 / getWeightCeilingTurret().multiplier + "\n"
              + "Weight Ceiling Lifting:"
              + 1 / getWeightCeilingLifting().multiplier + "\n"
              + "Weight Ceiling PowerAmp: "
              + 1 / getWeightCeilingPowerAmp().multiplier + "\n"
              + "Ignore Failed Equipment: \n" + printIgnoredFailedEquip();
    }

    /**
     * JAXB helper class for the ceilWeight tag.
     */
    @XmlType
    private static class WeightCeiling {
        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil engine = Ceil.HALF_TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil structure = Ceil.HALF_TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil armor = Ceil.HALF_TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil controls = Ceil.HALF_TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil weapons = Ceil.TON;

        @XmlElement(name = "targcomp")
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil targComp = Ceil.TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil turret = Ceil.HALF_TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil lifting = Ceil.HALF_TON;

        @XmlElement(name = "poweramp")
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil powerAmp = Ceil.HALF_TON;

        @XmlElement
        @XmlJavaTypeAdapter(CeilAdapter.class)
        Ceil gyro = Ceil.HALF_TON;

        WeightCeiling() {
        }

        /**
         * Replaces any weight ceiling that is {@code null} with its default value. JAXB sets an enum field to
         * {@code null} without reporting an error when the XML contains a value that doesn't match a {@link Ceil}
         * constant (e.g. {@code Half Ton} or an empty tag).
         *
         * @return the XML tag names of the values that were restored to their defaults
         */
        List<String> restoreInvalidValues() {
            WeightCeiling defaults = new WeightCeiling();
            List<String> restored = new ArrayList<>();
            if (engine == null) {
                engine = defaults.engine;
                restored.add("engine");
            }
            if (structure == null) {
                structure = defaults.structure;
                restored.add("structure");
            }
            if (armor == null) {
                armor = defaults.armor;
                restored.add("armor");
            }
            if (controls == null) {
                controls = defaults.controls;
                restored.add("controls");
            }
            if (weapons == null) {
                weapons = defaults.weapons;
                restored.add("weapons");
            }
            if (targComp == null) {
                targComp = defaults.targComp;
                restored.add("targcomp");
            }
            if (turret == null) {
                turret = defaults.turret;
                restored.add("turret");
            }
            if (lifting == null) {
                lifting = defaults.lifting;
                restored.add("lifting");
            }
            if (powerAmp == null) {
                powerAmp = defaults.powerAmp;
                restored.add("poweramp");
            }
            if (gyro == null) {
                gyro = defaults.gyro;
                restored.add("gyro");
            }
            return restored;
        }
    }

    /**
     * An adapter that unmarshal a comma-separated string of values into a list of values.
     */
    private static class CSVAdapter extends XmlAdapter<String, List<String>> {

        @Override
        public String marshal(final List<String> v) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Override
        public List<String> unmarshal(final String v) {
            List<String> list = new ArrayList<>();
            StringTokenizer st = new StringTokenizer(v, ",");

            while (st.hasMoreTokens()) {
                list.add(st.nextToken().trim());
            }

            return list;
        }

    }

    /**
     * Reads a {@link Ceil} value leniently, ignoring case, surrounding whitespace, and any underscores, spaces or
     * hyphens. This keeps older configuration files working, such as the {@code UnitVerifierOptions.xml} shipped
     * before September 2025 which used {@code HALFTON} instead of {@code HALF_TON}. Values that still don't match
     * a constant are read as {@code null} and later replaced by {@link #restoreInvalidWeightCeilings()}.
     */
    static class CeilAdapter extends XmlAdapter<String, Ceil> {

        @Override
        public Ceil unmarshal(String value) {
            if (value == null) {
                return null;
            }
            String normalized = normalize(value);
            if (normalized.isEmpty()) {
                return null;
            }
            for (Ceil ceil : Ceil.values()) {
                if (normalize(ceil.name()).equals(normalized)) {
                    return ceil;
                }
            }
            return null;
        }

        @Override
        public String marshal(Ceil value) {
            return (value == null) ? null : value.name();
        }

        private static String normalize(String value) {
            return value.replaceAll("[\\s_-]", "").toUpperCase(Locale.ROOT);
        }
    }
}
