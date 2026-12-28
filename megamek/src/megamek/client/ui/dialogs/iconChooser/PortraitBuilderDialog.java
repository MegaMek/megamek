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
package megamek.client.ui.dialogs.iconChooser;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.filechooser.FileNameExtensionFilter;

import jakarta.annotation.Nullable;
import megamek.MegaMek;
import megamek.client.ui.dialogs.buttonDialogs.AbstractButtonDialog;
import megamek.client.ui.hud.Hud;
import megamek.client.ui.hud.HudButton;
import megamek.client.ui.hud.HudCheckBox;
import megamek.client.ui.hud.HudSegmentedControl;
import megamek.client.ui.hud.HudStyle;
import megamek.client.ui.util.UIUtil;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.icons.portrait.PortraitAge;
import megamek.common.icons.portrait.PortraitBeard;
import megamek.common.icons.portrait.PortraitEyeColor;
import megamek.common.icons.portrait.PortraitGlasses;
import megamek.common.icons.portrait.PortraitHairColor;
import megamek.common.icons.portrait.PortraitMoustache;
import megamek.common.icons.portrait.PortraitPartCatalog;
import megamek.common.icons.portrait.PortraitPartCatalog.Background;
import megamek.common.icons.portrait.PortraitPartCatalog.Hairstyle;
import megamek.common.icons.portrait.PortraitPartCatalog.Head;
import megamek.common.icons.portrait.PortraitPartCatalog.Uniform;
import megamek.common.icons.portrait.PortraitRandomizer;
import megamek.common.icons.portrait.PortraitRecipe;
import megamek.common.icons.portrait.PortraitRole;
import megamek.common.icons.portrait.PortraitSection;
import megamek.common.icons.portrait.PortraitSubject;
import megamek.logging.MMLogger;

/**
 * Lets the player put a portrait together from parts: face, hair, facial hair, glasses, uniform and background. A
 * large preview sits beside one page per part, and each page shows the person with every choice for that part.
 */
public class PortraitBuilderDialog extends AbstractButtonDialog {
    private static final MMLogger LOGGER = MMLogger.create(PortraitBuilderDialog.class);

    private static final int PREVIEW_WIDTH = 256;
    private static final int PREVIEW_HEIGHT = 320;
    private static final int MARGIN = 16;
    private static final int GAP = 12;
    private static final int BUTTON_GAP = 8;
    private static final int DEFAULT_WIDTH = 980;
    private static final int DEFAULT_HEIGHT = 680;
    private static final int MINIMUM_WIDTH = 860;
    private static final int MINIMUM_HEIGHT = 540;
    private static final int YOUNGEST = 18;
    private static final int OLDEST = 80;

    private final transient PortraitPartCatalog catalog = BuiltPortraits.getCatalog();
    private final transient PortraitRandomizer randomizer = new PortraitRandomizer(catalog, new Random());
    private transient PortraitRecipe recipe;
    /** The real age of the person the portrait is for, or {@code null} if they have none and the player picks one. */
    private final @Nullable Integer personAge;
    private boolean isUpdatingControls = false;

    private final PreviewPicture preview = new PreviewPicture();
    private final JLabel summary = new JLabel();
    private final CardLayout pageLayout = new CardLayout();
    private final JPanel pages = Hud.transparentPanel(pageLayout);
    private PortraitSection currentPage = PortraitSection.FACE;
    private HudSegmentedControl<PortraitSection> pageSelector;
    private final Map<PortraitSection, JCheckBox> lockBoxes = new EnumMap<>(PortraitSection.class);
    private final Map<PortraitSection, PortraitOptionList> optionLists = new EnumMap<>(PortraitSection.class);

    private HudSegmentedControl<Boolean> choSex;
    private JSlider sldAge;
    private final JLabel ageLabel = Hud.caption("");
    private JComboBox<PortraitEyeColor> choEyeColor;
    private JComboBox<PortraitHairColor> choHairColor;
    private JComboBox<PortraitBeard> choBeard;
    private JComboBox<PortraitMoustache> choMoustache;
    private HudSegmentedControl<Boolean> choFacialHairShade;
    private JComboBox<PortraitRole> choUniformRole;
    private JComboBox<PortraitRole> choBackgroundRole;

    /**
     * @param parent    the dialog this one belongs to
     * @param frame     the frame this dialog belongs to
     * @param original  the portrait to change; if it is not a built one, or {@code null}, a random face is shown
     * @param personAge the real age of the person in years, which the portrait then always shows, or {@code null} if
     *                  the player can choose an age because the person has none
     */
    public PortraitBuilderDialog(JDialog parent, @Nullable JFrame frame, @Nullable Portrait original,
          @Nullable Integer personAge) {
        super(parent, frame, true,
              ResourceBundle.getBundle("megamek.client.messages", MegaMek.getMMOptions().getLocale()),
              "PortraitBuilderDialog", "PortraitBuilderDialog.title");
        this.personAge = personAge;
        PortraitRecipe originalRecipe = (original == null) ? null
              : BuiltPortraits.getRecipe(original.getCategory(), original.getFilename());
        recipe = (originalRecipe == null)
              ? randomizer.roll(new PortraitSubject(new Random().nextBoolean(), personAge, null, null))
              : catalog.withInstalledParts(originalRecipe);
        if (personAge != null) {
            recipe = recipe.withAge(personAge);
        }
        initialize();
        showRecipe();
    }

    /**
     * @return the portrait as it is shown now
     */
    public Portrait getPortrait() {
        return BuiltPortraits.toPortrait(recipe);
    }

    // region Layout
    @Override
    protected Container createCenterPane() {
        createControls();

        addPage(PortraitSection.FACE, field("sex", choSex), field("eyeColor", choEyeColor), createAgeField());
        addPage(PortraitSection.HAIR, field("hairColor", choHairColor));
        addPage(PortraitSection.FACIAL_HAIR, field("beard", choBeard), field("moustache", choMoustache),
              field("facialHairShade", choFacialHairShade));
        addPage(PortraitSection.GLASSES);
        addPage(PortraitSection.UNIFORM, field("role", choUniformRole));
        addPage(PortraitSection.BACKGROUND, field("role", choBackgroundRole));

        pageSelector = new HudSegmentedControl<>(List.of(PortraitSection.values()), this::pageLabel, 10,
              this::showPage);
        pageSelector.setName("pageSelector");
        pageSelector.setSegmentEnabled(PortraitSection.GLASSES, catalog.hasGlasses());
        pageSelector.setSelected(currentPage);

        int gap = UIUtil.scaleForGUI(GAP);
        JPanel body = new JPanel(new BorderLayout(gap, 0));
        body.setBackground(HudStyle.GROUND);
        int margin = UIUtil.scaleForGUI(MARGIN);
        body.setBorder(BorderFactory.createEmptyBorder(gap, margin, margin, margin));
        body.add(createPreviewPanel(), BorderLayout.LINE_START);
        body.add(pages, BorderLayout.CENTER);

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(Hud.commandBar(text("eyebrow"), text("title"), text("subtitle"), pageSelector),
              BorderLayout.NORTH);
        panel.add(body, BorderLayout.CENTER);
        panel.setPreferredSize(Hud.sizeWithinScreen(this, DEFAULT_WIDTH, DEFAULT_HEIGHT));
        setMinimumSize(Hud.sizeWithinScreen(this, MINIMUM_WIDTH, MINIMUM_HEIGHT));
        return panel;
    }

    private JComponent createPreviewPanel() {
        int buttonGap = UIUtil.scaleForGUI(BUTTON_GAP);
        JPanel buttons = Hud.transparentPanel(new GridLayout(0, 1, 0, buttonGap));
        buttons.add(new HudButton("btnRandomize", text("randomize.text"), text("randomize.toolTipText"), true,
              event -> randomize()));
        buttons.add(new HudButton("btnSavePicture", text("savePicture.text"), text("savePicture.toolTipText"),
              false, this::savePicture));
        buttons.setMinimumSize(buttons.getPreferredSize());
        buttons.setMaximumSize(new Dimension(preview.getMaximumSize().width, buttons.getPreferredSize().height));

        // this layout shrinks the picture, and not the buttons, when the window is too low for both
        JPanel panel = Hud.transparentPanel(null);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(preview);
        panel.add(Box.createVerticalStrut(buttonGap));
        panel.add(buttons);
        return panel;
    }

    /** The large picture of the person, which shrinks to fit a low window without changing its shape. */
    private static class PreviewPicture extends JComponent {
        private transient BufferedImage image;

        PreviewPicture() {
            Dimension size = UIUtil.scaleForGUI(PREVIEW_WIDTH, PREVIEW_HEIGHT);
            setPreferredSize(size);
            setMaximumSize(size);
            setMinimumSize(new Dimension(size.width / 4, size.height / 4));
            setAlignmentX(CENTER_ALIGNMENT);
        }

        void setImage(@Nullable BufferedImage image) {
            this.image = image;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (image == null) {
                return;
            }
            double scale = Math.min(getWidth() / (double) PREVIEW_WIDTH, getHeight() / (double) PREVIEW_HEIGHT);
            int width = (int) Math.round(PREVIEW_WIDTH * scale);
            int height = (int) Math.round(PREVIEW_HEIGHT * scale);
            int left = (getWidth() - width) / 2;
            Graphics2D picture = (Graphics2D) graphics.create();
            picture.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            picture.drawImage(image, left, 0, width, height, null);
            picture.setColor(HudStyle.BORDER_CYAN);
            picture.drawRect(left, 0, width - 1, height - 1);
            picture.dispose();
        }
    }

    private void createControls() {
        choSex = createSegments("sex", isFemale -> text(isFemale ? "women" : "men"), this::changeSex);
        choEyeColor = createChoice("eyeColor", List.of(PortraitEyeColor.values()),
              color -> text("eyeColor." + color.name()), color -> changeColors(recipe.hairColor(), color));
        choHairColor = createChoice("hairColor", List.of(PortraitHairColor.values()),
              color -> text("hairColor." + color.name()), color -> changeColors(color, recipe.eyeColor()));
        choBeard = createChoice("beard", List.of(PortraitBeard.values()),
              beard -> text("beard." + beard.name()),
              beard -> changeFacialHair(beard, recipe.moustache(), recipe.lighterFacialHair()));
        choMoustache = createChoice("moustache", List.of(PortraitMoustache.values()),
              moustache -> text("moustache." + moustache.name()),
              moustache -> changeFacialHair(recipe.beard(), moustache, recipe.lighterFacialHair()));
        choFacialHairShade = createSegments("facialHairShade", isLighter -> text(isLighter ? "lighter" : "darker"),
              isLighter -> changeFacialHair(recipe.beard(), recipe.moustache(), isLighter));
        choUniformRole = createRoleFilter();
        choBackgroundRole = createRoleFilter();
    }

    private JComponent createAgeField() {
        sldAge = new JSlider(YOUNGEST, OLDEST);
        sldAge.setName("age");
        sldAge.setOpaque(false);
        sldAge.setEnabled(personAge == null);
        sldAge.setToolTipText(text((personAge == null) ? "age.toolTipText" : "age.fixed.toolTipText"));
        sldAge.addChangeListener(event -> changeAge(sldAge.getValue(), sldAge.getValueIsAdjusting()));

        ageLabel.setLabelFor(sldAge);
        ageLabel.setToolTipText(sldAge.getToolTipText());
        JPanel panel = Hud.transparentPanel(new BorderLayout());
        panel.add(ageLabel, BorderLayout.NORTH);
        panel.add(sldAge, BorderLayout.CENTER);
        return panel;
    }

    /** Creates a role list that starts with an entry for every role, held as {@code null}. */
    private JComboBox<PortraitRole> createRoleFilter() {
        List<PortraitRole> roles = new ArrayList<>();
        roles.add(null);
        roles.addAll(List.of(PortraitRole.values()));
        JComboBox<PortraitRole> filter = createChoice("role", roles,
              role -> (role == null) ? text("anyRole") : role.getLabel(), role -> refreshOptions());
        filter.setMaximumRowCount(roles.size());
        return filter;
    }

    private HudSegmentedControl<Boolean> createSegments(String key, Function<Boolean, String> textOf,
          Consumer<Boolean> onChosen) {
        HudSegmentedControl<Boolean> choice = new HudSegmentedControl<>(List.of(true, false), textOf, 4, onChosen);
        choice.setName(key);
        choice.setToolTipText(text(key + ".toolTipText"));
        return choice;
    }

    private <T> JComboBox<T> createChoice(String key, List<T> entries, Function<T, String> textOf,
          Consumer<T> onChosen) {
        JComboBox<T> choice = new JComboBox<>();
        for (T entry : entries) {
            choice.addItem(entry);
        }
        choice.setName(key);
        choice.setToolTipText(text(key + ".toolTipText"));
        Hud.styleComboBox(choice, textOf);
        choice.addActionListener(event -> {
            if (!isUpdatingControls) {
                onChosen.accept(choice.getItemAt(choice.getSelectedIndex()));
            }
        });
        return choice;
    }

    private JComponent field(String key, JComponent control) {
        return Hud.field(text(key + ".text"), control);
    }

    private String pageLabel(PortraitSection section) {
        return text("page." + section.name());
    }

    private void addPage(PortraitSection section, JComponent... controls) {
        int gap = UIUtil.scaleForGUI(GAP);
        JPanel controlRow = Hud.transparentPanel(null);
        controlRow.setLayout(new BoxLayout(controlRow, BoxLayout.X_AXIS));
        for (JComponent control : controls) {
            controlRow.add(control);
            controlRow.add(Box.createHorizontalStrut(gap));
        }
        HudCheckBox lockBox = new HudCheckBox(text("lock.text"), text("lock.toolTipText"));
        lockBox.addActionListener(event -> updateSummary());
        lockBoxes.put(section, lockBox);
        JPanel controlPanel = Hud.transparentPanel(new BorderLayout());
        controlPanel.add(controlRow, BorderLayout.CENTER);
        controlPanel.add(lockBox, BorderLayout.LINE_END);

        PortraitOptionList optionList = new PortraitOptionList(section.name(), this::changeRecipe);
        optionLists.put(section, optionList);
        JScrollPane scrollPane = new JScrollPane(optionList);
        Hud.styleScrollPane(scrollPane);

        JPanel page = Hud.transparentPanel(new BorderLayout(0, UIUtil.scaleForGUI(BUTTON_GAP)));
        page.add(controlPanel, BorderLayout.NORTH);
        page.add(scrollPane, BorderLayout.CENTER);
        pages.add(page, section.name());
    }

    private void showPage(PortraitSection section) {
        currentPage = section;
        pageSelector.setSelected(section);
        pageLayout.show(pages, section.name());
        refreshOptions();
    }

    @Override
    protected JPanel createButtonPanel() {
        updateSummary();
        return Hud.footer(summary,
              new HudButton("cancelButton", resources.getString("Cancel.text"),
                    resources.getString("Cancel.toolTipText"), false, this::cancelActionPerformed),
              new HudButton("okButton", text("use.text"), text("use.toolTipText"), true,
                    this::okButtonActionPerformed));
    }

    /** Says in the footer which pages Randomize leaves alone, since only one page's tick box is in view. */
    private void updateSummary() {
        List<String> kept = new ArrayList<>();
        for (PortraitSection section : keptSections()) {
            kept.add(pageLabel(section));
        }
        summary.setText(kept.isEmpty() ? text("nothingKept") : (text("kept") + " " + String.join(", ", kept)));
    }

    private Set<PortraitSection> keptSections() {
        Set<PortraitSection> kept = EnumSet.noneOf(PortraitSection.class);
        for (Map.Entry<PortraitSection, JCheckBox> entry : lockBoxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                kept.add(entry.getKey());
            }
        }
        return kept;
    }

    private String text(String key) {
        return resources.getString("PortraitBuilderDialog." + key);
    }
    // endregion Layout

    // region Changing the portrait
    private void changeRecipe(PortraitRecipe newRecipe) {
        recipe = newRecipe;
        showPreview();
        updateControls();
    }

    /** Shows a portrait in which anything may have changed. */
    private void showRecipe() {
        showPreview();
        updateControls();
        refreshOptions();
    }

    private void showPreview() {
        preview.setImage(BuiltPortraits.buildImage(recipe));
    }

    private void updateControls() {
        isUpdatingControls = true;
        boolean isFemale = isFemale();
        choSex.setSelected(isFemale);
        choEyeColor.setSelectedItem(recipe.eyeColor());
        choHairColor.setSelectedItem(recipe.hairColor());
        int age = shownAge();
        sldAge.setValue(age);
        showAge(age);
        choBeard.setSelectedItem(recipe.beard());
        choMoustache.setSelectedItem(recipe.moustache());
        choFacialHairShade.setSelected(recipe.lighterFacialHair());
        pageSelector.setSegmentEnabled(PortraitSection.FACIAL_HAIR, !isFemale);
        isUpdatingControls = false;
        if (isFemale && (currentPage == PortraitSection.FACIAL_HAIR)) {
            showPage(PortraitSection.FACE);
        }
    }

    private boolean isFemale() {
        Head head = catalog.findHead(recipe.head());
        return (head != null) && head.isFemale();
    }

    /** @return the person's age; portraits from before faces could age do not say, so then it is about what they look */
    private int shownAge() {
        if (recipe.age() != null) {
            return recipe.age();
        }
        Head head = catalog.findHead(recipe.head());
        PortraitAge ageGroup = (head == null) ? PortraitAge.YOUNG : head.age();
        return switch (ageGroup) {
            case YOUNG -> 30;
            case MIDDLE -> 50;
            case OLD -> 70;
        };
    }

    private void showAge(int age) {
        ageLabel.setText((text("age.text") + " " + age).toUpperCase(Locale.ROOT));
    }

    /** Shows the person at another age. The faces to choose from follow once the slider is let go. */
    private void changeAge(int age, boolean isStillMoving) {
        if (isUpdatingControls) {
            return;
        }
        recipe = recipe.withAge(age);
        showAge(age);
        showPreview();
        if (!isStillMoving) {
            refreshOptions();
        }
    }

    private void changeSex(boolean isFemale) {
        if (isFemale != isFemale()) {
            Set<PortraitSection> kept = EnumSet.of(PortraitSection.UNIFORM, PortraitSection.BACKGROUND);
            recipe = randomizer.reroll(new PortraitSubject(isFemale, shownAge(), null, null), recipe, kept);
            showRecipe();
        }
    }

    private void changeColors(PortraitHairColor hairColor, PortraitEyeColor eyeColor) {
        recipe = recipe.withColors(hairColor, eyeColor);
        showRecipe();
    }

    private void changeFacialHair(PortraitBeard beard, PortraitMoustache moustache, boolean isLighter) {
        recipe = recipe.withFacialHair(beard, moustache, isLighter);
        showRecipe();
    }

    private void randomize() {
        recipe = randomizer.reroll(new PortraitSubject(isFemale(), personAge, uniformRole(), null), recipe, keptSections());
        showRecipe();
    }

    private @Nullable PortraitRole uniformRole() {
        return choUniformRole.getItemAt(choUniformRole.getSelectedIndex());
    }
    // endregion Changing the portrait

    // region Choices on the pages
    private void refreshOptions() {
        if (isUpdatingControls) {
            return;
        }
        for (PortraitOptionList optionList : optionLists.values()) {
            optionList.stopDrawing();
        }
        List<PortraitOptionList.Option> options = switch (currentPage) {
            case FACE -> faceOptions();
            case HAIR -> hairOptions();
            case FACIAL_HAIR -> facialHairOptions();
            case GLASSES -> glassesOptions();
            case UNIFORM -> uniformOptions();
            case BACKGROUND -> backgroundOptions();
        };
        optionLists.get(currentPage).showOptions(options, recipe);
    }

    private List<PortraitOptionList.Option> faceOptions() {
        boolean isFemale = isFemale();
        List<PortraitOptionList.Option> options = new ArrayList<>();
        for (Head head : catalog.people()) {
            if (head.isFemale() == isFemale) {
                options.add(new PortraitOptionList.Option(recipe.withHead(head.name()), ""));
            }
        }
        return options;
    }

    private List<PortraitOptionList.Option> hairOptions() {
        boolean isFemale = isFemale();
        List<PortraitOptionList.Option> options = new ArrayList<>();
        for (Hairstyle hairstyle : catalog.hairstyles()) {
            if (hairstyle.isFemale() == isFemale) {
                options.add(new PortraitOptionList.Option(recipe.withHairstyle(hairstyle.name()),
                      hairstyle.label()));
            }
        }
        return options;
    }

    /** Offers every beard on its own and every moustache on its own; the lists above combine them. */
    private List<PortraitOptionList.Option> facialHairOptions() {
        List<PortraitOptionList.Option> options = new ArrayList<>();
        for (PortraitBeard beard : PortraitBeard.values()) {
            options.add(new PortraitOptionList.Option(
                  recipe.withFacialHair(beard, PortraitMoustache.NONE, recipe.lighterFacialHair()),
                  text((beard == PortraitBeard.NONE) ? "cleanShaven" : ("beard." + beard.name()))));
        }
        for (PortraitMoustache moustache : PortraitMoustache.values()) {
            if (moustache != PortraitMoustache.NONE) {
                options.add(new PortraitOptionList.Option(
                      recipe.withFacialHair(PortraitBeard.NONE, moustache, recipe.lighterFacialHair()),
                      text("moustache." + moustache.name())));
            }
        }
        return options;
    }

    private List<PortraitOptionList.Option> glassesOptions() {
        List<PortraitOptionList.Option> options = new ArrayList<>();
        for (PortraitGlasses glasses : PortraitGlasses.values()) {
            if (catalog.hasGlasses(glasses)) {
                options.add(new PortraitOptionList.Option(recipe.withGlasses(glasses),
                      text("glasses." + glasses.name())));
            }
        }
        return options;
    }

    private List<PortraitOptionList.Option> uniformOptions() {
        PortraitRole role = uniformRole();
        List<PortraitOptionList.Option> options = new ArrayList<>();
        for (Uniform uniform : catalog.uniforms()) {
            if ((role == null) || uniform.roles().contains(role)) {
                options.add(new PortraitOptionList.Option(
                      recipe.withOutfit(uniform.name(), recipe.background()), ""));
            }
        }
        return options;
    }

    private List<PortraitOptionList.Option> backgroundOptions() {
        PortraitRole role = choBackgroundRole.getItemAt(choBackgroundRole.getSelectedIndex());
        List<PortraitOptionList.Option> options = new ArrayList<>();
        for (Background background : catalog.backgrounds()) {
            if ((role == null) || background.roles().contains(role)) {
                options.add(new PortraitOptionList.Option(
                      recipe.withOutfit(recipe.uniform(), background.name()), ""));
            }
        }
        return options;
    }
    // endregion Choices on the pages

    // region Buttons
    private void savePicture(ActionEvent event) {
        BufferedImage image = BuiltPortraits.buildImage(recipe);
        if (image == null) {
            return;
        }
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(text("savePicture.text"));
        fileChooser.setFileFilter(new FileNameExtensionFilter("PNG", "png"));
        fileChooser.setSelectedFile(new File("portrait.png"));
        if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File chosen = fileChooser.getSelectedFile();
        File file = chosen.getName().toLowerCase().endsWith(".png") ? chosen : new File(chosen.getPath() + ".png");
        if (file.exists() && (JOptionPane.showConfirmDialog(this,
              text("savePicture.overwrite") + "\n" + file.getName(), text("savePicture.text"),
              JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)) {
            return;
        }
        try {
            ImageIO.write(image, "png", file);
        } catch (IOException exception) {
            LOGGER.error(exception, "[PortraitBuilder] Could not save the picture to {}", file);
            JOptionPane.showMessageDialog(this, text("savePicture.failed"), text("savePicture.text"),
                  JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override
    public void setVisible(boolean isVisible) {
        super.setVisible(isVisible);
        // showing a modal dialog only returns once it is closed
        for (PortraitOptionList optionList : optionLists.values()) {
            optionList.stopDrawing();
        }
    }
    // endregion Buttons
}
