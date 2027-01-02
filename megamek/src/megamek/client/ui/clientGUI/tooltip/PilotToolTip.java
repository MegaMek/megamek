/*
 * Copyright (C) 2020-2026 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.tooltip;

import static megamek.client.ui.clientGUI.tooltip.TipUtil.getOptionList;
import static megamek.client.ui.clientGUI.tooltip.TipUtil.htmlSpacer;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import javax.imageio.ImageIO;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.util.UIUtil;
import megamek.common.Configuration;
import megamek.common.alphaStrike.AlphaStrikeElement;
import megamek.common.game.Game;
import megamek.common.game.InGameObject;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.options.OptionsConstants;
import megamek.common.options.PilotOptions;
import megamek.common.units.Crew;
import megamek.common.units.CrewArmorKitRules;
import megamek.common.units.Entity;
import megamek.common.units.Infantry;
import megamek.common.units.LAMPilot;
import megamek.common.units.MekWarrior;
import megamek.common.units.Tank;
import megamek.common.util.CrewSkillSummaryUtil;
import megamek.logging.MMLogger;

public final class PilotToolTip {
    private static final MMLogger LOGGER = MMLogger.create(PilotToolTip.class);

    /** the portrait base size */
    public static final int PORTRAIT_BASE_SIZE = 72;
    static final String TEMP_DIR = "/temp/";
    static final String PORTRAIT_PREFIX = "TT_Portrait_";
    static final String PNG_EXT = ".png";

    private static final GUIPreferences GUIP = GUIPreferences.getInstance();

    public static StringBuilder lobbyTip(InGameObject unit) {
        if (unit instanceof Entity) {
            return getPilotTipDetailed((Entity) unit, true);
        } else if (unit instanceof AlphaStrikeElement) {
            // TODO : Provide a suitable tip
            return new StringBuilder("AlphaStrikeElement " + ((AlphaStrikeElement) unit).getName());
        } else {
            return new StringBuilder("This type of object has currently tooltip.");
        }
    }

    public static StringBuilder getPilotTipDetailed(Entity entity, boolean showPortrait) {
        return getPilotTip(entity, true, showPortrait, true, false);
    }

    public static StringBuilder getPilotTipShort(Entity entity, boolean showPortrait, boolean report) {
        return getPilotTip(entity, false, showPortrait, false, report);
    }

    public static StringBuilder getPilotTipLine(Entity entity) {
        return crewInfoLine(entity);
    }

    // PRIVATE

    private static StringBuilder getPilotTip(final Entity entity, boolean detailed, boolean showPortrait,
          boolean showDefaultPortrait, boolean report) {
        String result = "";

        if (!detailed) {
            result += "<HR STYLE=WIDTH:90% />";
        }

        String rows = "";
        String row;
        String cols = "";

        // The crew info (names etc.) and portraits, if shown, are placed
        // in a table side by side
        if (showPortrait) {
            cols = crewPortraits(entity, showDefaultPortrait, report).toString();
        }

        cols += crewInfoCell(entity);
        cols += crewPickedUpCell(entity);
        row = UIUtil.tag("TR", "", cols);
        rows += row;
        String table = UIUtil.tag("TABLE", "CELLSPACING=0 CELLPADDING=2 BORDER=0", rows);
        result += UIUtil.tag("DIV", "width=100%", table);

        if (!detailed) {
            result += "<HR STYLE=WIDTH:90% />";
        } else {
            result += htmlSpacer(3);
        }

        return new StringBuilder().append(result);
    }

    /** The crew advantages and MD */
    public static StringBuilder getCrewAdvantages(Entity entity, boolean detailed) {
        String sCrewAdvantages = crewAdvantages(entity, detailed).toString();
        String result = htmlSpacer(3) + sCrewAdvantages;

        return new StringBuilder().append(result);
    }

    private static StringBuilder crewInfoLine(final Entity entity) {
        Game game = entity.getGame();
        // Effective entity skill for the whole crew
        boolean rpg_skills = game.getOptions().booleanOption(OptionsConstants.RPG_RPG_GUNNERY);
        String col = CrewSkillSummaryUtil.getSkillNames(entity) + ": "
              + CrewSkillSummaryUtil.getEffectiveSkillsAsString(entity, rpg_skills);
        String crewStatus = crewStatusDescription(entity.getCrew());
        if (!crewStatus.isEmpty()) {
            String attr = String.format("FACE=Dialog COLOR=%s", UIUtil.toColorHexString(GUIP.getWarningColor()));
            col += " " + UIUtil.tag("FONT", attr, crewStatus);
        }
        String implantAdjustments = CrewSkillSummaryUtil.getImplantAdjustmentsDescription(entity);
        if (!implantAdjustments.isEmpty()) {
            col += "<BR>" + implantAdjustments;
        }
        col = UIUtil.tag("TD", "", col);
        String rows = UIUtil.tag("TR", "", col);
        String table = UIUtil.tag("TABLE", "CELLSPACING=0 CELLPADDING=0 BORDER=0", rows);
        return new StringBuilder(table);
    }

    /**
     * Names the state of the crew as a whole when it can no longer act, so the one-line crew summary tells a unit whose
     * crew was killed apart from one that is only immobilized. A crew that is doomed (killed this phase, removed at the
     * end of it) already counts as dead.
     *
     * @param crew the unit's crew
     *
     * @return "Crew Dead" or "Crew Unconscious", or an empty String while any crew member can still act or the unit
     *       has no crew slots at all
     */
    static String crewStatusDescription(Crew crew) {
        // A crew without slots is never active, so Crew.isUnconscious() would wrongly report it as knocked out
        if (crew.getSlotCount() == 0) {
            return "";
        }
        if (crew.isDead() || crew.isDoomed()) {
            return Messages.getString("BoardView1.Tooltip.CrewDead");
        }
        if (crew.isUnconscious()) {
            return Messages.getString("BoardView1.Tooltip.CrewUnconscious");
        }
        return "";
    }

    /** Returns a tooltip part with names and skills of the crew. */
    private static StringBuilder crewInfoCell(final Entity entity) {
        Crew crew = entity.getCrew();
        Game game = entity.getGame();
        StringBuilder result = new StringBuilder();

        // Name / Callsign and Status for each crew member
        for (int i = 0; i < crew.getSlotCount(); i++) {
            String sCrew = "";
            if (crew.isMissing(i)) {
                continue;
            }

            if ((crew.getNickname(i) != null) && !crew.getNickname(i).isBlank()) {
                String sNickName = UIUtil.tag("B", "", crew.getNickname(i).toUpperCase());
                String attr = String.format("FACE=Dialog COLOR=%s", UIUtil.toColorHexString(UIUtil.uiNickColor()));
                sCrew += UIUtil.tag("FONT", attr, sNickName);
            } else if ((crew.getName(i) != null) && !crew.getName(i).isBlank()) {
                sCrew += crew.getName(i) + " ";
            } else {
                sCrew += Messages.getString("BoardView1.Tooltip.Pilot");
            }

            if (crew.getSlotCount() > 1) {
                sCrew += " \u2B1D " + crew.getCrewType().getRoleName(i) + " "; // middot
            }

            if (!crew.getStatusDesc(i).isEmpty()) {
                String attr = String.format("FACE=Dialog COLOR=%s", UIUtil.toColorHexString(GUIP.getWarningColor()));
                sCrew += UIUtil.tag("FONT", attr, crew.getStatusDesc(i));
            }
            result.append(sCrew).append("<BR>");

            // Multi-crew cockpits list each crew member's aptitudes under their name
            if (crew.getSlotCount() > 1) {
                String naturalAptitudes = naturalAptitudesDescription(entity, i);
                if (!naturalAptitudes.isEmpty()) {
                    result.append(naturalAptitudes).append("<BR>");
                }
            }
        }

        // Effective entity skill for the whole crew
        boolean rpg_skills = game.getOptions().booleanOption(OptionsConstants.RPG_RPG_GUNNERY);
        result.append(CrewSkillSummaryUtil.getSkillNames(entity))
              .append(": ")
              .append(CrewSkillSummaryUtil.getEffectiveSkillsAsString(entity, rpg_skills));
        String implantAdjustments = CrewSkillSummaryUtil.getImplantAdjustmentsDescription(entity);
        if (!implantAdjustments.isEmpty()) {
            result.append("<BR>").append(implantAdjustments);
        }
        if (crew.getSlotCount() == 1) {
            String naturalAptitudes = naturalAptitudesDescription(entity, 0);
            if (!naturalAptitudes.isEmpty()) {
                result.append("<BR>").append(naturalAptitudes);
            }
        }
        String fontSizeAttr = String.format("class=%s", GUIP.getUnitToolTipFontSizeMod());
        result = new StringBuilder(UIUtil.tag("span", fontSizeAttr, result.toString()));
        String col = UIUtil.tag("TD", "align=\"left\"", result.toString());

        return new StringBuilder().append(col);
    }

    /**
     * Lists a crew member's Natural Aptitudes, e.g. "Natural Aptitude: Piloting, Gunnery". The Artillery aptitude is
     * only listed when the separate Artillery skill is in use, as otherwise artillery is fired with Gunnery, and the
     * Small Arms aptitude only when the crew could end up fighting on foot.
     *
     * @param entity the unit
     * @param pos    the crew slot
     *
     * @return the description, or an empty String if the crew member has no Natural Aptitudes
     *
     * @author Illiani
     * @since 0.51.01
     */
    private static String naturalAptitudesDescription(final Entity entity, final int pos) {
        Crew crew = entity.getCrew();
        Game game = entity.getGame();
        boolean isUseArtillerySkill = (game != null)
              && game.getOptions().booleanOption(OptionsConstants.RPG_ARTILLERY_SKILL);

        List<String> naturalAptitudes = new ArrayList<>();
        if (crew.isHasNaturalAptitudePiloting(pos)) {
            String pilotingKey = "BoardView1.Tooltip.NaturalAptitude.Piloting";
            if (entity instanceof Tank) {
                pilotingKey = "BoardView1.Tooltip.NaturalAptitude.Driving";
            } else if (entity instanceof Infantry) {
                pilotingKey = "BoardView1.Tooltip.NaturalAptitude.AntiMek";
            }
            naturalAptitudes.add(Messages.getString(pilotingKey));
        }
        if ((crew instanceof LAMPilot lamPilot) && lamPilot.isHasNaturalAptitudePilotingAero()) {
            naturalAptitudes.add(Messages.getString("BoardView1.Tooltip.NaturalAptitude.PilotingAero"));
        }
        if (crew.isHasNaturalAptitudeGunnery(pos)) {
            naturalAptitudes.add(Messages.getString("BoardView1.Tooltip.NaturalAptitude.Gunnery"));
        }
        if ((crew instanceof LAMPilot lamPilot) && lamPilot.isHasNaturalAptitudeGunneryAero()) {
            naturalAptitudes.add(Messages.getString("BoardView1.Tooltip.NaturalAptitude.GunneryAero"));
        }
        if (isUseArtillerySkill && crew.isHasNaturalAptitudeArtillery(pos)) {
            naturalAptitudes.add(Messages.getString("BoardView1.Tooltip.NaturalAptitude.Artillery"));
        }
        // Small Arms is only used once the crew is on foot, which only happens with the personal equipment rule
        boolean isSmallArmsInPlay = CrewArmorKitRules.isRuleInPlay(game) && CrewArmorKitRules.canWearArmorKit(entity);
        if (isSmallArmsInPlay && crew.isHasNaturalAptitudeSmallArms(pos)) {
            naturalAptitudes.add(Messages.getString("BoardView1.Tooltip.NaturalAptitude.SmallArms"));
        }

        if (naturalAptitudes.isEmpty()) {
            return "";
        }

        return Messages.getString("BoardView1.Tooltip.NaturalAptitudes") + ' ' + String.join(", ", naturalAptitudes);
    }

    /** Returns a tooltip part with any pilots picked up by this unit. */
    private static StringBuilder crewPickedUpCell(final Entity entity) {
        Game game = entity.getGame();

        String pickedUp = game.getEntitiesVector().stream()
              .filter(e -> (e.isDeployed()
                    && ((e instanceof MekWarrior) && ((MekWarrior) e).getPickedUpById() == entity.getId())))
              .map(e -> e.getCrew().getName())
              .collect(Collectors.joining(", "));

        String col = "";

        if (!pickedUp.isEmpty()) {
            String attr = String.format("FACE=Dialog COLOR=%s", UIUtil.toColorHexString(GUIP.getCautionColor()));
            pickedUp = UIUtil.tag("FONT", attr, Messages.getString("BoardView1.Tooltip.PickedUp") + pickedUp);
            String fontSizeAttr = String.format("class=%s", GUIP.getUnitToolTipFontSizeMod());
            pickedUp = UIUtil.tag("span", fontSizeAttr, pickedUp);
            col = UIUtil.tag("TD", "", pickedUp);
        }

        return new StringBuilder().append(col);
    }

    /** Returns a tooltip part with crew portraits. */
    private static StringBuilder crewPortraits(final Entity entity, boolean showDefaultPortrait, boolean report) {
        Crew crew = entity.getCrew();
        StringBuilder col = new StringBuilder();

        for (int i = 0; i < crew.getSlotCount(); i++) {
            if ((!showDefaultPortrait) && crew.getPortrait(i).isDefault()) {
                continue;
            }
            if (BuiltPortraits.isInPreparation(crew.getPortrait(i))) {
                // the lobby builds this tooltip again when the picture is ready
                continue;
            }
            Image baseImage = crew.getPortrait(i).getBaseImage();
            if (baseImage == null) {
                continue;
            }
            try {
                // Adjust the portrait size to the GUI scale and number of pilots
                float imgSize = UIUtil.scaleForGUI(PORTRAIT_BASE_SIZE);
                imgSize /= 0.2f * (crew.getSlotCount() - 1) + 1;
                Image portrait = baseImage.getScaledInstance(-1, (int) imgSize,
                      Image.SCALE_SMOOTH);
                String img = "";

                if (!report) {
                    try {
                        // Write the scaled portrait to file
                        // This is done to avoid using HTML rescaling on the portrait which does
                        // not do any smoothing and has hideous results
                        String tempPath = cachePath(crew, i);
                        File tempFile = new File(tempPath);
                        if (!tempFile.exists()) {
                            BufferedImage bufferedImage = new BufferedImage(portrait.getWidth(null),
                                  portrait.getHeight(null), BufferedImage.TYPE_INT_RGB);
                            bufferedImage.getGraphics().drawImage(portrait, 0, 0, null);
                            ImageIO.write(bufferedImage, "PNG", tempFile);
                        }
                        img = "<IMG SRC=file:" + tempPath + ">";
                    } catch (Exception e) {
                        // when an error occurs, do not display any image
                    }
                } else {
                    // span crew tag replaced later in Client.receiveReport with crew portrait
                    img = UIUtil.tag("span", "crew='" + entity.getId() + ":" + i + "'", "");
                }

                col.append(UIUtil.tag("TD", "VALIGN=TOP", img));
            } catch (Exception e) {
                LOGGER.error("", e);
            }
        }

        return new StringBuilder().append(col);
    }

    /**
     * Returns a tooltip part with crew advantages. When detailed is true, the advantages will be fully listed,
     * otherwise only the groups and number of advantages per group are given.
     */
    private static StringBuilder crewAdvantages(final Entity entity, boolean detailed) {
        String result;
        String sOptionList;
        Crew crew = entity.getCrew();
        // The Edge group (Edge points and their triggers) is only meaningful when the Edge game option is enabled.
        // When it is disabled, hide the whole group so it doesn't clutter the unit card (issue #7142).
        Game game = entity.getGame();
        boolean edgeEnabled = (game == null) || game.getOptions().booleanOption(OptionsConstants.EDGE);
        // Pass entity to getOptionList so it can add prosthetic enhancement details during generation
        sOptionList = getOptionList(crew.getOptions().getGroups(),
              groupKey -> (!edgeEnabled && PilotOptions.EDGE_ADVANTAGES.equals(groupKey)) ? 0
                    : crew.countOptions(groupKey),
              detailed, entity);

        String attr = String.format("FACE=Dialog COLOR=%s", UIUtil.toColorHexString(GUIP.getUnitToolTipQuirkColor()));
        sOptionList = UIUtil.tag("FONT", attr, sOptionList);
        String fontSizeAttr = String.format("class=%s", GUIP.getUnitToolTipFontSizeMod());
        result = UIUtil.tag("span", fontSizeAttr, sOptionList);

        return new StringBuilder().append(result);
    }

    private PilotToolTip() {
    }

    public static void deleteImageCache() {
        String tempPath = Configuration.imagesDir() + TEMP_DIR;
        String filter = PORTRAIT_PREFIX + "*" + PNG_EXT;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(Paths.get(tempPath), filter)) {
            StreamSupport.stream(stream.spliterator(), true)
                  .forEach(p -> {
                      try {
                          Files.delete(p);
                      } catch (Exception ex) {
                          LOGGER.error(ex, "Unable To Delete File In Cache: {}", ex.getMessage());
                      }
                  });
        } catch (Exception ex) {
            LOGGER.error(ex, "Unable To open directory stream: {}", ex.getMessage());
        }
    }

    /**
     * The portrait is part of the name. When another player changes a portrait, this client only receives the changed
     * unit and nothing deletes the picture made of the old portrait, so the new one must not share its file.
     */
    private static String cachePath(Crew crew, int pos) {
        Portrait portrait = crew.getPortrait(pos);
        int portraitHash = Objects.hash(portrait.getCategory(), portrait.getFilename());
        return Configuration.imagesDir() + TEMP_DIR + PORTRAIT_PREFIX + crew.getExternalIdAsString() + "_" + pos + "_"
              + Integer.toHexString(portraitHash) + PNG_EXT;
    }

    /** Deletes the picture made of the portrait that the crew member has now, if they have one. */
    public static void deleteImageCache(Crew crew, int pos) {
        if (crew.getPortrait(pos) == null) {
            return;
        }
        File tempFile = new File(cachePath(crew, pos));
        try {
            Files.deleteIfExists(tempFile.toPath());
        } catch (Exception ex) {
            LOGGER.error(ex, "Unable To Delete File: {}", ex.getMessage());
        }
    }
}
