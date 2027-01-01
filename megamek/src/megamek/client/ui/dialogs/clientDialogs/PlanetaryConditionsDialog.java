/*
 * Copyright (C) 2000-2004 Ben Mazur (bmazur@sev.org)
 * Copyright (C) 2008-2026 The MegaMek Team. All Rights Reserved.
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

/*
 * PlanetaryConditionsDialog.java
 */
package megamek.client.ui.dialogs.clientDialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.function.Function;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

import megamek.client.ui.Messages;
import megamek.client.ui.buttons.DialogButton;
import megamek.client.ui.clientGUI.CancelAction;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.clientGUI.CloseAction;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.util.UIUtil;
import megamek.client.ui.util.UIUtil.Content;
import megamek.client.ui.util.UIUtil.FixedYPanel;
import megamek.client.ui.util.UIUtil.OptionPanel;
import megamek.client.ui.util.UIUtil.TipLabel;
import megamek.codeUtilities.MathUtility;
import megamek.common.Configuration;
import megamek.common.game.Game;
import megamek.common.planetaryConditions.Atmosphere;
import megamek.common.planetaryConditions.AtmosphericTaint;
import megamek.common.planetaryConditions.BlowingSand;
import megamek.common.planetaryConditions.EMI;
import megamek.common.planetaryConditions.Fog;
import megamek.common.planetaryConditions.Light;
import megamek.common.planetaryConditions.PlanetaryConditions;
import megamek.common.planetaryConditions.Weather;
import megamek.common.planetaryConditions.Wind;
import megamek.common.planetaryConditions.WindDirection;
import megamek.common.rules.core.CoreRulesEnvironment;
import megamek.common.util.ImageUtil;
import megamek.common.util.StringUtil;
import megamek.common.util.fileUtils.MegaMekFile;

/**
 * A dialog that allows for customization of planetary conditions
 *
 * @author Jay Lawson
 * @author Simon
 */
public class PlanetaryConditionsDialog extends ClientDialog implements FocusListener {

    /** Creates new PlanetaryConditionsDialog and takes the conditions from the client's Game. */
    public PlanetaryConditionsDialog(ClientGUI cl) {
        super(cl.getFrame(), Messages.getString("PlanetaryConditionsDialog.title"), true);
        setupDialog();
        update(cl.getClient().getGame().getPlanetaryConditions());
    }

    /** Creates new PlanetaryConditionsDialog and sets the given conditions. Used for scenarios. */
    public PlanetaryConditionsDialog(JFrame frame, PlanetaryConditions conditions) {
        super(frame, Messages.getString("PlanetaryConditionsDialog.title"), true);
        setupDialog();
        update(conditions);
    }

    /** Sets the dialog visible and returns true if the user pressed the Okay button. */
    public boolean showDialog() {
        userResponse = false;
        setVisible(true);
        return userResponse;
    }

    /** Returns the conditions chosen by the player. */
    public PlanetaryConditions getConditions() {
        setConditions();
        return conditions;
    }

    /** Stores the given conditions and updates the dialog fields. */
    public void update(PlanetaryConditions planetConditions) {
        conditions = (PlanetaryConditions) planetConditions.clone();
        refreshValues();
        adaptToWeatherAtmosphere();
    }

    // PRIVATE

    private PlanetaryConditions conditions;
    private static final String PCD = "PlanetaryConditionsDialog.";
    private final JLabel labLight = new JLabel(Messages.getString(PCD + "labLight"), SwingConstants.RIGHT);
    private final JComboBox<Light> comLight = new JComboBox<>(Light.values());
    private final JLabel labWeather = new TipLabel(Messages.getString(PCD + "labWeather"), SwingConstants.RIGHT);
    private final JComboBox<Weather> comWeather = new JComboBox<>(Weather.values());
    private final JLabel labWind = new TipLabel(Messages.getString(PCD + "labWind"), SwingConstants.RIGHT);
    private final JComboBox<Wind> comWind = new JComboBox<>(Wind.values());
    private final JLabel labMinWind = new JLabel(Messages.getString(PCD + "labMinWind"), SwingConstants.RIGHT);
    private final JComboBox<Wind> comWindFrom = new JComboBox<>(Wind.values());
    private final JLabel labMaxWind = new JLabel(Messages.getString(PCD + "labMaxWind"), SwingConstants.RIGHT);
    private final JComboBox<Wind> comWindTo = new JComboBox<>(Wind.values());
    private final JLabel labWindDirection = new JLabel(Messages.getString(PCD + "labWindDirection"),
          SwingConstants.RIGHT);
    private final JComboBox<WindDirection> comWindDirection = new JComboBox<>(WindDirection.values());
    private final JLabel labAtmosphere = new TipLabel(Messages.getString(PCD + "labAtmosphere"), SwingConstants.RIGHT);
    private final JComboBox<Atmosphere> comAtmosphere = new JComboBox<>(Atmosphere.values());
    private final JLabel labAtmosphericTaint = new TipLabel(Messages.getString(PCD + "labAtmosphericTaint"),
          SwingConstants.RIGHT);
    private final JComboBox<AtmosphericTaint> comAtmosphericTaint = new JComboBox<>(AtmosphericTaint.values());
    private final JLabel labFog = new TipLabel(Messages.getString(PCD + "labFog"), SwingConstants.RIGHT);
    private final JComboBox<Fog> comFog = new JComboBox<>(Fog.values());
    private final JLabel labBlowingSands = new TipLabel(Messages.getString(PCD + "BlowingSands"), SwingConstants.RIGHT);
    private final JCheckBox chkBlowingSands = new JCheckBox();
    private final JLabel labShiftWindDir = new JLabel(Messages.getString(PCD + "shiftWindDir"), SwingConstants.RIGHT);
    private final JCheckBox chkShiftWindDir = new JCheckBox();
    private final JLabel labShiftWindStr = new JLabel(Messages.getString(PCD + "shiftWindStr"), SwingConstants.RIGHT);
    private final JCheckBox chkShiftWindStr = new JCheckBox();
    private final JTextField fldTemp = new JTextField(4);
    private final JLabel labTemp = new TipLabel(Messages.getString(PCD + "labTemp"), SwingConstants.RIGHT);
    private final JLabel labExtremeTemperature = new JLabel(Messages.getString(PCD + "labExtremeTemperature"),
          SwingConstants.RIGHT);
    private final JComboBox<CoreTemperature> comExtremeTemperature = new JComboBox<>(CoreTemperature.values());
    private final JTextField fldGrav = new JTextField(4);
    private final JLabel labGrav = new TipLabel(Messages.getString(PCD + "labGrav"), SwingConstants.RIGHT);
    private final JLabel labEMI = new JLabel(Messages.getString(PCD + "EMI"), SwingConstants.RIGHT);
    private final JCheckBox chkEMI = new JCheckBox();
    private final JLabel labTerrainAffected = new JLabel(Messages.getString(PCD + "TerrainAffected"),
          SwingConstants.RIGHT);
    private final JCheckBox chkTerrainAffected = new JCheckBox();

    private final JButton butOkay = new DialogButton(Messages.getString("Okay"));
    private final JButton butCancel = new DialogButton(Messages.getString("Cancel"));

    private boolean userResponse;

    private void setupDialog() {
        comWeather.setRenderer(conditionRenderer(PlanetaryConditionsDialog::weatherEffect));
        comWind.setRenderer(conditionRenderer(PlanetaryConditionsDialog::windEffect));
        comWindFrom.setRenderer(conditionRenderer(PlanetaryConditionsDialog::windEffect));
        comWindTo.setRenderer(conditionRenderer(PlanetaryConditionsDialog::windEffect));
        comFog.setRenderer(conditionRenderer(PlanetaryConditionsDialog::fogEffect));
        if (Game.rulesManager.getRulesEnvironment().usesStandardWindRules()) {
            comWeather.removeItem(Weather.BLIZZARD);
        }
        JPanel mainPanel = new JPanel();
        add(mainPanel, BorderLayout.CENTER);
        add(buttonPanel(), BorderLayout.PAGE_END);

        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.add(headerSection());
        mainPanel.add(generalSection());
        mainPanel.add(weatherSection());
        mainPanel.add(dynamicSection());
        mainPanel.add(Box.createVerticalGlue());

        String closeAction = "closeAction";
        final KeyStroke escape = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(escape, closeAction);
        getRootPane().getInputMap(JComponent.WHEN_FOCUSED).put(escape, closeAction);
        getRootPane().getActionMap().put(closeAction, new CloseAction(this));

        pack();
        center();
    }

    private JPanel headerSection() {
        JPanel result = new FixedYPanel();
        result.setAlignmentX(Component.LEFT_ALIGNMENT);
        File iconFile = new MegaMekFile(Configuration.widgetsDir(), "Planetary.png").getFile();
        Image image = ImageUtil.loadImageFromFile(iconFile.toString());
        Icon planetIcon = new ImageIcon(image.getScaledInstance(UIUtil.scaleForGUI(40), -1, Image.SCALE_SMOOTH));
        JLabel planetLabel = new JLabel(Messages.getString("PlanetaryConditionsDialog.title"),
              planetIcon,
              SwingConstants.CENTER);
        planetLabel.setIconTextGap(12);
        planetLabel.setBorder(new EmptyBorder(15, 0, 10, 0));
        result.add(planetLabel);
        return result;
    }

    private JPanel generalSection() {
        JPanel result = new OptionPanel("PlanetaryConditionsDialog.header.general");
        Content panContent = new Content(new GridLayout(8, 2, 10, 5));
        result.add(panContent);
        panContent.add(labTemp);
        panContent.add(fldTemp);
        panContent.add(labExtremeTemperature);
        panContent.add(comExtremeTemperature);
        panContent.add(labGrav);
        panContent.add(fldGrav);
        panContent.add(labLight);
        panContent.add(comLight);
        panContent.add(labAtmosphere);
        panContent.add(comAtmosphere);
        panContent.add(labAtmosphericTaint);
        panContent.add(comAtmosphericTaint);
        panContent.add(labEMI);
        panContent.add(chkEMI);
        panContent.add(labTerrainAffected);
        panContent.add(chkTerrainAffected);
        return result;
    }

    private JPanel weatherSection() {
        JPanel result = new OptionPanel("PlanetaryConditionsDialog.header.weather");
        Content panContent = new Content(new GridLayout(5, 2, 10, 5));
        result.add(panContent);
        panContent.add(labWeather);
        panContent.add(comWeather);
        panContent.add(labWind);
        panContent.add(comWind);
        panContent.add(labWindDirection);
        panContent.add(comWindDirection);
        panContent.add(labFog);
        panContent.add(comFog);
        panContent.add(labBlowingSands);
        panContent.add(chkBlowingSands);
        return result;
    }

    private JPanel dynamicSection() {
        JPanel result = new OptionPanel("PlanetaryConditionsDialog.header.dynamic");
        Content panContent = new Content(new GridLayout(4, 2, 10, 5));
        result.add(panContent);
        panContent.add(labShiftWindDir);
        panContent.add(chkShiftWindDir);
        panContent.add(labShiftWindStr);
        panContent.add(chkShiftWindStr);
        panContent.add(labMinWind);
        panContent.add(comWindFrom);
        panContent.add(labMaxWind);
        panContent.add(comWindTo);
        return result;
    }

    private JPanel buttonPanel() {
        JPanel result = new JPanel(new FlowLayout());
        butOkay.addActionListener(listener);
        result.add(butOkay);
        result.add(new DialogButton(new CancelAction(this)));
        return result;
    }

    /** Adds all required listeners for the dialog fields. */
    private void addListeners() {
        comAtmosphere.addActionListener(listener);
        fldTemp.addFocusListener(this);
        comExtremeTemperature.addActionListener(listener);
        comLight.addActionListener(listener);
        comAtmosphere.addActionListener(listener);
        fldGrav.addFocusListener(this);
        comWind.addActionListener(listener);
        comWeather.addActionListener(listener);
        comFog.addActionListener(listener);
        comAtmosphericTaint.addActionListener(listener);
        chkShiftWindStr.addActionListener(listener);
        chkBlowingSands.addActionListener(listener);
        comWindFrom.addActionListener(listener);
        comWindTo.addActionListener(listener);
    }

    /** Removes all listeners from the dialog fields. */
    private void removeListeners() {
        comAtmosphere.removeActionListener(listener);
        fldTemp.removeFocusListener(this);
        comExtremeTemperature.removeActionListener(listener);
        comLight.removeActionListener(listener);
        comAtmosphere.removeActionListener(listener);
        fldGrav.removeFocusListener(this);
        comWind.removeActionListener(listener);
        comWeather.removeActionListener(listener);
        comFog.removeActionListener(listener);
        comAtmosphericTaint.removeActionListener(listener);
        chkShiftWindStr.removeActionListener(listener);
        chkBlowingSands.removeActionListener(listener);
        comWindFrom.removeActionListener(listener);
        comWindTo.removeActionListener(listener);
    }

    /** Updates the dialog fields with values from the stored conditions. */
    private void refreshValues() {
        removeListeners();
        comLight.setSelectedItem(conditions.getLight());
        comWeather.setSelectedItem(conditions.getWeather());
        comWind.setSelectedItem(conditions.getWind());
        comWindFrom.setSelectedItem(conditions.getWindMin());
        comWindTo.setSelectedItem(conditions.getWindMax());
        comWindDirection.setSelectedItem(conditions.getWindDirection());
        comAtmosphere.setSelectedItem(conditions.getAtmosphere());
        comAtmosphericTaint.setSelectedItem(conditions.getAtmosphericTaint());
        comFog.setSelectedItem(conditions.getFog());
        chkBlowingSands.setSelected(conditions.isBlowingSand());
        chkShiftWindDir.setSelected(conditions.shiftingWindDirection());
        chkShiftWindStr.setSelected(conditions.shiftingWindStrength());
        fldTemp.setText(Integer.toString(conditions.getTemperature()));
        comExtremeTemperature.setSelectedItem(coreTemperatureFor(conditions.getTemperature()));
        fldGrav.setText(Float.toString(conditions.getGravity()));
        chkEMI.setSelected(conditions.getEMI().isEMI());
        chkTerrainAffected.setSelected(conditions.isTerrainAffected());
        addListeners();
        refreshWindShift();
    }

    /**
     * Updates the stored conditions from the dialog fields.
     */
    private void setConditions() {
        // make the changes to the planetary conditions
        conditions.setLight(comLight.getItemAt(comLight.getSelectedIndex()));
        conditions.setWeather(comWeather.getItemAt(comWeather.getSelectedIndex()));
        conditions.setWind(comWind.getItemAt(comWind.getSelectedIndex()));
        conditions.setWindDirection(comWindDirection.getItemAt(comWindDirection.getSelectedIndex()));
        refreshWindRange();
        conditions.setAtmosphere(comAtmosphere.getItemAt(comAtmosphere.getSelectedIndex()));
        conditions.setAtmosphericTaint(comAtmosphericTaint.getItemAt(comAtmosphericTaint.getSelectedIndex()));
        conditions.setFog(comFog.getItemAt(comFog.getSelectedIndex()));
        BlowingSand blowingSand = chkBlowingSands.isSelected() ?
              BlowingSand.BLOWING_SAND :
              BlowingSand.BLOWING_SAND_NONE;
        conditions.setBlowingSand(blowingSand);
        conditions.setShiftingWindDirection(chkShiftWindDir.isSelected());
        conditions.setShiftingWindStrength(chkShiftWindStr.isSelected());
        conditions.setTemperature(StringUtil.toInt(fldTemp.getText(), 25));
        conditions.setGravity(StringUtil.toFloat(fldGrav.getText(), 1.0f));
        EMI emi = chkEMI.isSelected() ? EMI.EMI : EMI.EMI_NONE;
        conditions.setEMI(emi);
        conditions.setTerrainAffected(chkTerrainAffected.isSelected());
    }

    /**
     * Validates the current entries in the dialog. Any conflicting entries are marked and a helper tooltip attached.
     * Does not change entries.
     */
    private boolean validateEntries() {
        StringBuilder tempTip = new StringBuilder();
        StringBuilder weatherTip = new StringBuilder();
        StringBuilder gravTip = new StringBuilder();
        StringBuilder windTip = new StringBuilder();
        StringBuilder atmosphereTip = new StringBuilder();
        StringBuilder sandTip = new StringBuilder();
        Weather weather = comWeather.getItemAt(comWeather.getSelectedIndex());
        int temp = MathUtility.parseInt(fldTemp.getText(), 0);
        if ((temp > 200) || (temp < -200)) {
            tempTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.tempRange"));
        }

        float grav = MathUtility.parseFloat(fldGrav.getText(), 1.0f);
        if ((grav < 0.1) || (grav > 10.0)) {
            gravTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.gravRange"));
        }

        Wind wind = comWind.getItemAt(comWind.getSelectedIndex());
        Atmosphere atmosphere = comAtmosphere.getItemAt(comAtmosphere.getSelectedIndex());

        boolean blowingSandsLessThanModerateGale = chkBlowingSands.isSelected() && wind.isWeakerThan(Wind.MOD_GALE);
        boolean shiftWindsLessThanModerateGale = chkShiftWindStr.isSelected() &&
              conditions.getWindMax().isWeakerThan(Wind.MOD_GALE);
        if (blowingSandsLessThanModerateGale || shiftWindsLessThanModerateGale) {
            windTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.sandsLost"));
            sandTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.sandsLost"));
        }

        if (atmosphere.isTrace() && wind.isLightGale()) {
            atmosphereTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.traceLightGale"));
            windTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.traceLightGale"));
        }

        // The following temperature checks are not exactly what the rules demand, but see the comment above.
        boolean standardSnowTemperatures = Game.rulesManager.getRulesEnvironment()
              .usesStandardSnowTemperatureRestrictions();
        if (!Game.rulesManager.getRulesEnvironment().weatherAllowedAtTemperature(weather, temp)) {
            tempTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.coreWeatherTemperature"));
            weatherTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.coreWeatherTemperature"));
        }
        if (weather.isLightSnowOrSleetOrLightHailOrHeavyHail() && (temp > -40)
              && (standardSnowTemperatures || !weather.isLightSnow())) {
            tempTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.lightSnowTemp"));
            weatherTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.lightSnowTemp"));
        }

        if (weather.isModerateSnowOrHeavySnowOrSnowFlurries() && (temp > -50) && standardSnowTemperatures) {
            tempTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.modSnowTemp"));
            weatherTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.modSnowTemp"));
        }

        if (weather.isIceStorm() && (temp > -60)) {
            tempTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.iceStormTemp"));
            weatherTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.iceStormTemp"));
        }

        if (chkShiftWindStr.isSelected()) {
            if (comWind.getItemAt(comWind.getSelectedIndex()).isWeakerThan(conditions.getWindMin()) ||
                  comWind.getItemAt(comWind.getSelectedIndex()).isStrongerThan(conditions.getWindMax())) {
                windTip.append(Messages.getString("PlanetaryConditionsDialog.invalid.windRange"));
            }
        }

        refreshWarning(labTemp, tempTip);
        refreshWarning(labWeather, weatherTip);
        refreshWarning(labAtmosphere, atmosphereTip);
        refreshWarning(labGrav, gravTip);
        refreshWarning(labWind, windTip);
        refreshWarning(labBlowingSands, sandTip);

        return (tempTip.isEmpty()) &&
              (weatherTip.isEmpty()) &&
              (atmosphereTip.isEmpty()) &&
              (sandTip.isEmpty()) &&
              (windTip.isEmpty()) &&
              (gravTip.isEmpty());
    }

    /**
     * Marks the given label red and adds the given tooltip text if isValid is false, otherwise resets the label color
     * and removes the tooltip.
     */
    private void refreshWarning(JLabel label, StringBuilder text) {
        if (text.isEmpty()) {
            label.setForeground(null);
            label.setToolTipText(null);
        } else {
            label.setForeground(GUIPreferences.getInstance().getWarningColorForTheme());
            label.setToolTipText(text.toString());
        }
    }

    /**
     * Updates the enabled state of some fields based on the atmosphere setting. Also resets the state for some
     * settings, e.g. vacuum will set wind and weather to none.
     */
    private void adaptToWeatherAtmosphere() {
        boolean isVacuum = comAtmosphere.getItemAt(comAtmosphere.getSelectedIndex()).isVacuum();
        boolean isTraceOrThin = comAtmosphere.getItemAt(comAtmosphere.getSelectedIndex()).isTraceOrThin();
        boolean isDense = !isVacuum && !isTraceOrThin;
        Weather weather = comWeather.getItemAt(comWeather.getSelectedIndex());

        removeListeners();
        if (isTraceOrThin) {
            comWeather.setSelectedItem(Weather.CLEAR);
            comFog.setSelectedItem(Fog.FOG_NONE);
        }
        if (isVacuum) {
            comWind.setSelectedItem(Wind.CALM);
            chkBlowingSands.setSelected(false);
            chkShiftWindDir.setSelected(false);
            chkShiftWindStr.setSelected(false);
            comWind.setSelectedItem(Wind.CALM);
            comWeather.setSelectedItem(Weather.CLEAR);
            comFog.setSelectedItem(Fog.FOG_NONE);
            // There is no air in a vacuum for a taint to be carried in.
            comAtmosphericTaint.setSelectedItem(AtmosphericTaint.BREATHABLE);
        }
        if (weather.isGustingRainOrSnowFlurriesOrIceStormOrLightningStorm()) {
            chkShiftWindStr.setSelected(false);
            switch (weather) {
                case LIGHTNING_STORM:
                case SNOW_FLURRIES:
                case ICE_STORM:
                    comWind.setSelectedItem(Wind.MOD_GALE);
                    break;
                case GUSTING_RAIN:
                    comWind.setSelectedItem(Wind.STRONG_GALE);
                default:
            }
        }
        addListeners();
        labWeather.setEnabled(isDense);
        comWeather.setEnabled(isDense);
        labFog.setEnabled(isDense);
        comFog.setEnabled(isDense);
        labAtmosphericTaint.setEnabled(!isVacuum);
        comAtmosphericTaint.setEnabled(!isVacuum);
        labWind.setEnabled(!isVacuum && !weather.isGustingRainOrSnowFlurriesOrIceStormOrLightningStorm());
        comWind.setEnabled(!isVacuum && !weather.isGustingRainOrSnowFlurriesOrIceStormOrLightningStorm());
        labBlowingSands.setEnabled(!isVacuum);
        chkBlowingSands.setEnabled(!isVacuum);
        labShiftWindDir.setEnabled(!isVacuum);
        chkShiftWindDir.setEnabled(!isVacuum);
        labShiftWindStr.setEnabled(!isVacuum && !weather.isGustingRainOrSnowFlurriesOrIceStormOrLightningStorm());
        chkShiftWindStr.setEnabled(!isVacuum && !weather.isGustingRainOrSnowFlurriesOrIceStormOrLightningStorm());
        comWindDirection.setEnabled(!isVacuum);
        labWindDirection.setEnabled(!isVacuum);
        refreshWindShift();
    }

    /** Sets the temperature to at most -40, -50 or -60 for snow conditions. */
    private void adaptTemperature() {
        Weather weather = comWeather.getItemAt(comWeather.getSelectedIndex());
        if ((weather.isLightSnow() || weather.isModerateSnow() || weather.isSnowFlurries()
              || weather.isHeavySnow() || weather.isBlizzard())
              && !Game.rulesManager.getRulesEnvironment().usesStandardSnowTemperatureRestrictions()) {
            return;
        }
        int maxTemp = switch (weather) {
            case LIGHT_SNOW, SLEET, LIGHT_HAIL, HEAVY_HAIL -> -40;
            case HEAVY_SNOW, MOD_SNOW, SNOW_FLURRIES -> -50;
            case ICE_STORM -> -60;
            default -> 200;
        };
        setMaximumTemperature(maxTemp);
        setExtremeTemperatureSelection(MathUtility.parseInt(fldTemp.getText(), 25));
    }

    /** Sets the wind to at least moderate gale if Blowing Sands is activated. */
    private void adaptWindToBlowingSands() {
        if (chkBlowingSands.isSelected()) {
            setMinimumWind();
        }
    }

    /** Updates the enabled state of the shifting wind strength fields. */
    private void refreshWindShift() {
        labMinWind.setEnabled(chkShiftWindStr.isSelected());
        comWindFrom.setEnabled(chkShiftWindStr.isSelected());
        labMaxWind.setEnabled(chkShiftWindStr.isSelected());
        comWindTo.setEnabled(chkShiftWindStr.isSelected());
    }

    /** Sets wind strength to Moderate Gale if it is less than that. */
    private void setMinimumWind() {
        if (comWind.getItemAt(comWind.getSelectedIndex()).isWeakerThan(Wind.MOD_GALE)) {
            removeListeners();
            comWind.setSelectedItem(Wind.MOD_GALE);
            addListeners();
        }
    }

    /** Sets the temperature to the given value if it is higher than that. */
    private void setMaximumTemperature(int maxTemp) {
        int currentTemp = MathUtility.parseInt(fldTemp.getText(), 200);
        if (currentTemp > maxTemp) {
            removeListeners();
            fldTemp.setText(Integer.toString(maxTemp));
            addListeners();
        }
    }

    ActionListener listener = new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {

            if (e.getSource() == butOkay) {
                userResponse = true;
                setConditions();
                setVisible(false);

            } else if (e.getSource() == butCancel) {
                setVisible(false);

            } else if ((e.getSource() instanceof JComboBox<?>) || (e.getSource() instanceof JCheckBox)) {
                if (e.getSource() == comExtremeTemperature) {
                    CoreTemperature selectedTemperature = (CoreTemperature) comExtremeTemperature.getSelectedItem();
                    if (selectedTemperature != null) {
                        fldTemp.setText(Integer.toString(selectedTemperature.temperature()));
                    }
                }
                if (e.getSource() == chkBlowingSands) {
                    adaptWindToBlowingSands();
                }
                if (e.getSource() == comAtmosphere) {
                    adaptToWeatherAtmosphere();
                }
                if (e.getSource() == comWeather) {
                    adaptToWeatherAtmosphere();
                    adaptTemperature();
                    if (comWeather.getSelectedItem() == Weather.BLIZZARD) {
                        setMinimumWind();
                    }
                }
                if (e.getSource() == chkShiftWindStr) {
                    refreshWindShift();
                }
                if ((e.getSource() == comWindFrom) || (e.getSource() == comWindTo)) {
                    refreshWindRange();
                }
                butOkay.setEnabled(validateEntries());
            }
        }
    };

    /**
     * Extracts the minimum and maximum wind from the two combo boxes. Also, if the current wind is outside that range,
     * sets the current wind to the closer border of that range.
     */
    private void refreshWindRange() {
        Wind min = Wind.getWind(Math.min(comWindFrom.getSelectedIndex(), comWindTo.getSelectedIndex()));
        Wind max = Wind.getWind(Math.max(comWindFrom.getSelectedIndex(), comWindTo.getSelectedIndex()));
        conditions.setWindMin(min);
        conditions.setWindMax(max);
        removeListeners();
        if (comWind.getItemAt(comWind.getSelectedIndex()).isWeakerThan(min)) {
            comWind.setSelectedItem(min);
        }
        if (comWind.getItemAt(comWind.getSelectedIndex()).isStrongerThan(max)) {
            comWind.setSelectedItem(max);
        }
        addListeners();
    }

    @Override
    public void focusLost(FocusEvent e) {
        setExtremeTemperatureSelection(MathUtility.parseInt(fldTemp.getText(), 25));
        butOkay.setEnabled(validateEntries());
    }

    @Override
    public void focusGained(FocusEvent e) {}

    private void setExtremeTemperatureSelection(int temperature) {
        comExtremeTemperature.removeActionListener(listener);
        comExtremeTemperature.setSelectedItem(coreTemperatureFor(temperature));
        comExtremeTemperature.addActionListener(listener);
    }

    private static ListCellRenderer<Object> conditionRenderer(Function<Object, String> effect) {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
                  boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value != null) {
                    label.setText(value + " (" + effect.apply(value) + ")");
                }
                return label;
            }
        };
    }

    private static String weatherEffect(Object value) {
        Weather weather = (Weather) value;
        String effectKey = switch (weather) {
            case HEAVY_RAIN, DOWNPOUR -> "rain";
            case GUSTING_RAIN -> "rainAndWind";
            case LIGHT_SNOW, MOD_SNOW, SNOW_FLURRIES, HEAVY_SNOW -> "snowfall";
            case BLIZZARD -> "snowfallWindLowVisibility";
            default -> "noEffect";
        };
        return Messages.getString(PCD + "coreEffect." + effectKey);
    }

    private static String windEffect(Object value) {
        Wind wind = (Wind) value;
        String effect = wind.isWeakerThan(Wind.MOD_GALE) ? "noEffect" : "wind";
        return Messages.getString(PCD + "coreEffect." + effect);
    }

    private static String fogEffect(Object value) {
        Fog fog = (Fog) value;
        String effect = fog.isFogNone() ? "noEffect" : "lowVisibility";
        return Messages.getString(PCD + "coreEffect." + effect);
    }

    private static CoreTemperature coreTemperatureFor(int temperature) {
        if (temperature >= CoreRulesEnvironment.EXTREME_HEAT_LEVEL_THREE) {
            return CoreTemperature.HEAT_3;
        } else if (temperature >= CoreRulesEnvironment.EXTREME_HEAT_LEVEL_TWO) {
            return CoreTemperature.HEAT_2;
        } else if (temperature >= CoreRulesEnvironment.EXTREME_HEAT_LEVEL_ONE) {
            return CoreTemperature.HEAT_1;
        } else if (temperature <= CoreRulesEnvironment.EXTREME_COLD_LEVEL_THREE) {
            return CoreTemperature.COLD_3;
        } else if (temperature <= CoreRulesEnvironment.EXTREME_COLD_LEVEL_TWO) {
            return CoreTemperature.COLD_2;
        } else if (temperature <= CoreRulesEnvironment.EXTREME_COLD_LEVEL_ONE) {
            return CoreTemperature.COLD_1;
        }
        return CoreTemperature.NONE;
    }

    private enum CoreTemperature {
        NONE("extremeTemperature.none", 25),
        HEAT_1("extremeTemperature.heat1", CoreRulesEnvironment.EXTREME_HEAT_LEVEL_ONE + 5),
        HEAT_2("extremeTemperature.heat2", CoreRulesEnvironment.EXTREME_HEAT_LEVEL_TWO + 5),
        HEAT_3("extremeTemperature.heat3", CoreRulesEnvironment.EXTREME_HEAT_LEVEL_THREE + 5),
        COLD_1("extremeTemperature.cold1", CoreRulesEnvironment.EXTREME_COLD_LEVEL_ONE - 5),
        COLD_2("extremeTemperature.cold2", CoreRulesEnvironment.EXTREME_COLD_LEVEL_TWO - 5),
        COLD_3("extremeTemperature.cold3", CoreRulesEnvironment.EXTREME_COLD_LEVEL_THREE - 5);

        private final String messageKey;
        private final int temperature;

        CoreTemperature(String messageKey, int temperature) {
            this.messageKey = messageKey;
            this.temperature = temperature;
        }

        public int temperature() {
            return temperature;
        }

        @Override
        public String toString() {
            return Messages.getString(PCD + messageKey);
        }
    }
}
