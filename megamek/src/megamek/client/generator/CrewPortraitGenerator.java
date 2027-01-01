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
package megamek.client.generator;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

import jakarta.annotation.Nullable;
import megamek.common.enums.Gender;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.icons.portrait.PortraitAncestry;
import megamek.common.icons.portrait.PortraitImplantKind;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;
import megamek.common.icons.portrait.PortraitRecipe;
import megamek.common.icons.portrait.PortraitRole;
import megamek.common.icons.portrait.PortraitSubject;
import megamek.common.options.OptionsConstants;
import megamek.common.options.PilotOptions;
import megamek.common.preference.PreferenceManager;
import megamek.common.units.Crew;
import megamek.common.units.Entity;
import megamek.logging.MMLogger;

/** Builds random portraits for the crews of units, to suit their gender, their name and the unit they crew. */
public final class CrewPortraitGenerator {
    private static final MMLogger LOGGER = MMLogger.create(CrewPortraitGenerator.class);

    private CrewPortraitGenerator() {}

    /**
     * Builds a random portrait for one crew member.
     *
     * @param entity the unit they crew
     * @param name   their full name
     * @param gender their gender; if it was never set, one is rolled
     *
     * @return the portrait, or {@code null} if the portrait parts are not installed
     */
    public static @Nullable Portrait generate(Entity entity, String name, Gender gender) {
        return BuiltPortraits.createRandom(describe(entity, name, gender));
    }

    /**
     * Builds a random portrait for every crew member who has none, if the player's client settings ask for that. A
     * gender that was never set is rolled and kept, so that it goes with the portrait from then on.
     *
     * @param entities the units that are about to join the game; their owners must be set
     */
    public static void fillInMissing(Collection<Entity> entities) {
        if (!PreferenceManager.getClientPreferences().generatePortraits()) {
            LOGGER.debug("[PortraitBuilder] Missing portraits are not generated: switched off in the client settings");
            return;
        }
        if (!BuiltPortraits.isAvailable()) {
            LOGGER.debug("[PortraitBuilder] Missing portraits are not generated: the portrait parts are not installed");
            return;
        }
        int builtPortraits = 0;
        int keptPortraits = 0;
        for (Entity entity : entities) {
            Crew crew = entity.getCrew();
            for (int slot = 0; (crew != null) && (slot < crew.getSlotCount()); slot++) {
                if (!crew.getPortrait(slot).hasDefaultFilename()) {
                    keptPortraits++;
                    continue;
                }
                if (giveNewPortrait(entity, crew, slot)) {
                    builtPortraits++;
                }
            }
        }
        LOGGER.info("[PortraitBuilder] Generated {} missing portraits for {} new units, kept {} portraits",
              builtPortraits, entities.size(), keptPortraits);
    }

    /**
     * Builds a new random portrait for every member of a crew. A gender that was never set is rolled and kept, so that
     * it goes with the portrait from then on.
     *
     * @param entity the unit whose crew gets new portraits; its owner must be set
     *
     * @return how many portraits were built; 0 if the portrait parts are not installed
     */
    public static int replaceAll(Entity entity) {
        Crew crew = entity.getCrew();
        int builtPortraits = 0;
        for (int slot = 0; slot < crew.getSlotCount(); slot++) {
            if (giveNewPortrait(entity, crew, slot)) {
                builtPortraits++;
            }
        }
        return builtPortraits;
    }

    /**
     * Replaces the built portraits that no longer match the gender of the crew member, if the player's client settings
     * ask for generated portraits. Random names bring a random gender with them. Pictures from files are left alone,
     * because nothing says who they show.
     *
     * @param entity the unit whose crew got new names
     */
    public static void replaceMismatched(Entity entity) {
        Crew crew = entity.getCrew();
        for (int slot = 0; slot < crew.getSlotCount(); slot++) {
            Portrait portrait = crew.getPortrait(slot);
            Portrait matching = matchGender(entity, portrait, crew.getName(slot), crew.getGender(slot));
            if (matching != portrait) {
                crew.setPortrait(matching, slot);
            }
        }
    }

    /**
     * Finds the portrait for one crew member whose gender may have changed, by the rules of
     * {@link #replaceMismatched(Entity)}.
     *
     * @param entity   the unit they crew
     * @param portrait the portrait they have now
     * @param name     their full name
     * @param gender   their gender
     *
     * @return a new portrait if the one they have no longer matches their gender, otherwise the one they have
     */
    public static Portrait matchGender(Entity entity, Portrait portrait, String name, Gender gender) {
        if (!PreferenceManager.getClientPreferences().generatePortraits()) {
            return portrait;
        }
        PortraitRecipe recipe = BuiltPortraits.getRecipe(portrait.getCategory(), portrait.getFilename());
        Head head = (recipe == null) ? null : BuiltPortraits.getCatalog().findHead(recipe.head());
        if ((head == null) || (head.isFemale() == gender.isFemale())) {
            return portrait;
        }
        Portrait newPortrait = generate(entity, name, gender);
        if (newPortrait == null) {
            return portrait;
        }
        LOGGER.debug("[PortraitBuilder] New portrait for {}, whose gender changed", name);
        return newPortrait;
    }

    private static boolean giveNewPortrait(Entity entity, Crew crew, int slot) {
        if (!BuiltPortraits.isAvailable()) {
            return false;
        }
        if (crew.getGender(slot) == Gender.RANDOMIZE) {
            crew.setGender(RandomGenderGenerator.generate(), slot);
        }
        Portrait portrait = generate(entity, crew.getName(slot), crew.getGender(slot));
        if (portrait == null) {
            return false;
        }
        crew.setPortrait(portrait, slot);
        return true;
    }

    /**
     * Gathers what is known about one crew member, for a portrait that suits them.
     *
     * @param entity the unit they crew
     * @param name   their full name
     * @param gender their gender; if it was never set, one is rolled
     *
     * @return what is known about them; MegaMek's pilots have no age
     */
    public static PortraitSubject describe(Entity entity, String name, Gender gender) {
        Gender knownGender = (gender == Gender.RANDOMIZE) ? RandomGenderGenerator.generate() : gender;
        return new PortraitSubject(knownGender.isFemale(),
              null,
              PortraitRole.forCrewOf(entity),
              findAncestry(name, entity.getOwner().getName()),
              findImplants(entity.getCrew().getOptions()));
    }

    /**
     * @param options the implants and abilities of a crew
     *
     * @return the kinds of implants to show in their portraits
     */
    public static Set<PortraitImplantKind> findImplants(PilotOptions options) {
        return findImplants(options::booleanOption);
    }

    /**
     * Finds the implants that show in a portrait. Others, such as artificial limbs, a pain shunt or an ear implant, are
     * out of sight.
     *
     * @param hasImplant says whether someone has the implant with the given option name
     *
     * @return the kinds of implants to show
     */
    public static Set<PortraitImplantKind> findImplants(Predicate<String> hasImplant) {
        Set<PortraitImplantKind> implants = EnumSet.noneOf(PortraitImplantKind.class);
        if (hasImplant.test(OptionsConstants.MD_EI_IMPLANT)) {
            implants.add(PortraitImplantKind.IMAGING);
        }
        if (hasImplant.test(OptionsConstants.MD_DERMAL_ARMOR)
              || hasImplant.test(OptionsConstants.MD_DERMAL_CAMO_ARMOR)) {
            implants.add(PortraitImplantKind.ARMOR);
        }
        if (hasImplant.test(OptionsConstants.MD_VDNI)
              || hasImplant.test(OptionsConstants.MD_BVDNI)
              || hasImplant.test(OptionsConstants.MD_PROTO_DNI)) {
            implants.add(PortraitImplantKind.SOCKETS);
        }
        // a multi-modal implant does what the single ones do, so it takes their place
        if (hasImplant.test(OptionsConstants.MD_MM_IMPLANTS)
              || hasImplant.test(OptionsConstants.MD_ENH_MM_IMPLANTS)) {
            implants.add(PortraitImplantKind.MASK);
        } else if (hasImplant.test(OptionsConstants.MD_CYBER_IMP_VISUAL)
              || hasImplant.test(OptionsConstants.MD_CYBER_IMP_LASER)
              || hasImplant.test(OptionsConstants.MD_CYBER_IMP_TELE)) {
            implants.add(PortraitImplantKind.EYE);
        }
        return implants;
    }

    /**
     * @param name    a full name, given name first
     * @param faction the faction the name was made for
     *
     * @return the mix of features that suits the name, or {@code null} if the name is not in the name lists
     */
    public static @Nullable PortraitAncestry findAncestry(String name, String faction) {
        Integer ethnicCode = RandomNameGenerator.getInstance().rollEthnicCodeOf(name, faction);
        return (ethnicCode == null) ? null : BuiltPortraits.getCatalog().ancestryOfNames(ethnicCode);
    }
}
