/*
  Copyright (C) 2005, 2006 Ben Mazur (bmazur@sev.org)
 * Copyright © 2013 Edward Cullen (eddy@obsessedcomputers.co.uk)
 * Copyright (C) 2005-2026 The MegaMek Team. All Rights Reserved.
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

package megamek;

import java.awt.Color;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;

import io.sentry.Sentry;
import jakarta.annotation.Nullable;
import megamek.client.ui.clientGUI.ButtonOrderPreferences;
import megamek.client.ui.clientGUI.MegaMekGUI;
import megamek.client.ui.dialogs.MMAboutDialog;
import megamek.client.ui.preferences.SuitePreferences;
import megamek.client.ui.util.FontHandler;
import megamek.client.ui.util.FontRenderingDefaults;
import megamek.client.ui.util.LauncherReadySignal;
import megamek.common.commandLine.AbstractCommandLineParser;
import megamek.common.commandLine.ClientServerCommandLineParser;
import megamek.common.commandLine.MegaMekCommandLineFlag;
import megamek.common.commandLine.MegaMekCommandLineParser;
import megamek.common.net.marshalling.SanityInputFilter;
import megamek.common.preference.PreferenceManager;
import megamek.common.ui.RATGeneratorEditor;
import megamek.common.util.HardwareDescription;
import megamek.logging.MMLogger;
import megamek.server.DedicatedServer;
import megamek.server.admin.MasterPasswordFile;
import megamek.server.admin.MasterPasswordSetup;
import megamek.utilities.GifWriter;

/**
 * This is the primary MegaMek class.
 *
 * @author mev
 */
public class MegaMek {
    private static final SuitePreferences mmPreferences = new SuitePreferences();
    private static final MMOptions mmOptions = new MMOptions();

    private static final NumberFormat numberFormatter = NumberFormat.getInstance(SuiteOptions.getNumberFormatLocale());

    private static final MMLogger LOGGER = MMLogger.create(MegaMek.class);
    private static final SanityInputFilter sanityInputFilter = new SanityInputFilter();
    private static final Color TABLE_ALTERNATE_ROW_COLOR = new Color(125, 125, 125, 50);

    private static String originProject = "Unknown";

    public static void main(String... args) {
        // Must run before anything touches fonts or Swing; see FontRenderingDefaults (MekHQ #11387).
        FontRenderingDefaults.apply();
        Locale.setDefault(Locale.Category.FORMAT, SuiteOptions.getNumberFormatLocale());
        originProject = MMConstants.PROJECT_NAME;
        ObjectInputFilter.Config.setSerialFilter(sanityInputFilter);

        // Configure Sentry with defaults. Although the client defaults to enabled, the properties file is used to
        // disable it and additional configuration can be done inside the sentry.properties file. The defaults for
        // everything else is set here.
        Sentry.init(options -> {
            options.setEnableExternalConfiguration(true);
            options.setDsn("https://b1720cb789ec56df7df9610dfa463c09@sentry.tapenvy.us/8");
            options.setEnvironment("production");
            options.setTracesSampleRate(1.0);
            options.setProfilesSampleRate(1.0);
            options.setEnableAppStartProfiling(true);
            options.setDebug(true);
            options.setServerName("MegaMekClient");
            options.setRelease(SuiteConstants.VERSION.toString());
        });

        ToolTipManager.sharedInstance().setDismissDelay(Integer.MAX_VALUE);

        // First, create a global default exception handler
        Thread.setDefaultUncaughtExceptionHandler((thread, t) -> {
            final String name = t.getClass().getName();
            final String message = String.format(MMLoggingConstants.UNHANDLED_EXCEPTION, name);
            final String title = String.format(MMLoggingConstants.UNHANDLED_EXCEPTION_TITLE, name);
            LOGGER.errorDialog(t, message, title);
        });

        // Second, let's handle logging
        initializeLogging(MMConstants.PROJECT_NAME);

        // Third, Command Line Arguments and Startup
        MegaMekCommandLineParser parser = new MegaMekCommandLineParser(args);

        // Parse the command line arguments and throw an error if needed.
        try {
            parser.parse();
        } catch (AbstractCommandLineParser.ParseException e) {
            LOGGER.fatal(e, String.format(MMLoggingConstants.AP_INCORRECT_ARGUMENTS, e.getMessage(), parser.help()));
            System.exit(1);
        }

        // log jvm parameters
        LOGGER.info(ManagementFactory.getRuntimeMXBean().getInputArguments());

        String[] restArgs = parser.getRestArgs();

        if (parser.setMasterPassword()) {
            // optional argument: the key file, for a server started with -master_password_file
            Path keyFile = (restArgs.length > 0) ? Path.of(restArgs[0]) : MasterPasswordFile.DEFAULT_PATH;
            System.exit(MasterPasswordSetup.runInConsole(keyFile));
            return;
        }

        if (parser.dedicatedServer()) {
            startDedicatedServer(restArgs);
            return;
        }

        getMMPreferences().loadFromFile(SuiteConstants.MM_PREFERENCES_FILE);
        initializeSuiteGraphicalSetups(MMConstants.PROJECT_NAME);

        if (parser.host()) {
            startHost(restArgs);
            return;
        }

        if (parser.client()) {
            startClient(restArgs);
            return;
        }

        if (parser.quick()) {
            startQuickLoad(restArgs);
            return;
        }
        if (parser.writeGif()) {
            startGifWriter(restArgs);
            return;
        }
        if (parser.ratGenEditor()) {
            RATGeneratorEditor.main(restArgs);
        } else {
            startGUI();
        }
    }

    /**
     * Sets the origin project to the given String. The origin project is the one whose main() method has been executed
     * to arrive here. Therefore, this method should only be called from any of the main() methods. Used for logging
     * purposes.
     *
     * @param originProject The origin project name, e.g. MMLConstants.PROJECT_NAME
     */
    public static void setOriginProject(String originProject) {
        MegaMek.originProject = originProject;
    }

    /**
     * The origin project name, i.e. the project whose main() method was executed to arrive here. As this is only a
     * project name and not necessarily set, it should be used only for logging purposes.
     *
     * @return The name of the origin project, typically either of (MM/MML/MHQ)Constants.PROJECT_NAME
     */
    public static String getOriginProject() {
        return originProject;
    }

    public static void initializeLogging(final String originProject) {
        LOGGER.info(getUnderlyingInformation(originProject));
    }

    public static SuitePreferences getMMPreferences() {
        return mmPreferences;
    }

    public static MMOptions getMMOptions() {
        return mmOptions;
    }

    /**
     * This function returns the memory used in the heap (heap memory - free memory).
     *
     * @return memory used in kB
     */
    public static String getMemoryUsed() {
        long heap = Runtime.getRuntime().totalMemory();
        long free = Runtime.getRuntime().freeMemory();
        return numberFormatter.format((heap - free) / 1024) + " kB";
    }

    /**
     * Starts a dedicated server with the arguments in args. See {@link DedicatedServer#start(String[])} for more
     * information.
     *
     * @param args the arguments to the dedicated server.
     */
    private static void startDedicatedServer(String... args) {
        LOGGER.info(MMLoggingConstants.SC_STARTING_DEDICATED_SERVER, ClientServerCommandLineParser.redactedForLog(args));
        DedicatedServer.start(args);
    }

    /**
     * Skip splash GUI, starts a host :megamek:run --args='-host'
     */
    private static void startHost(String... args) {
        ClientServerCommandLineParser parser = new ClientServerCommandLineParser(args,
              MegaMekCommandLineFlag.HOST.toString(),
              false,
              false,
              true);

        try {
            parser.parse();
        } catch (AbstractCommandLineParser.ParseException e) {
            final String message = String.format(MMLoggingConstants.AP_INCORRECT_ARGUMENTS,
                  e.getMessage(),
                  parser.help());
            LOGGER.error(e, message);
            System.exit(1);
        }

        ClientServerCommandLineParser.Resolver resolver = parser.getResolver(null,
              MMConstants.DEFAULT_PORT,
              MMConstants.LOCALHOST,
              PreferenceManager.getClientPreferences().getLastPlayerName());

        LOGGER.info(MMLoggingConstants.SC_STARTING_HOST_SERVER, ClientServerCommandLineParser.redactedForLog(args));

        SwingUtilities.invokeLater(() -> {
            MegaMekGUI mmg = new MegaMekGUI();
            mmg.start(false);

            File gameFile = resolver.getSaveGameFile();
            mmg.startHost(resolver.password,
                  resolver.port,
                  resolver.registerServer,
                  resolver.announceUrl,
                  resolver.mailPropertiesFile,
                  gameFile,
                  resolver.playerName);
        });
    }

    /**
     * Skip splash GUI, starts a host with using quicksave file
     */
    private static void startQuickLoad(String... args) {
        ClientServerCommandLineParser parser = new ClientServerCommandLineParser(args,
              MegaMekCommandLineFlag.HOST.toString(),
              false,
              false,
              true);

        try {
            parser.parse();
        } catch (AbstractCommandLineParser.ParseException e) {
            LOGGER.error(e, String.format(MMLoggingConstants.AP_INCORRECT_ARGUMENTS, e.getMessage(), parser.help()));
            System.exit(1);
        }

        ClientServerCommandLineParser.Resolver resolver = parser.getResolver(null,
              MMConstants.DEFAULT_PORT,
              MMConstants.LOCALHOST,
              PreferenceManager.getClientPreferences().getLastPlayerName());

        LOGGER.info(MMLoggingConstants.SC_STARTING_HOST_SERVER, ClientServerCommandLineParser.redactedForLog(args));

        SwingUtilities.invokeLater(() -> {
            MegaMekGUI mmg = new MegaMekGUI();
            mmg.start(false);

            File gameFile = getQuickSaveFile();

            mmg.startHost(resolver.password,
                  resolver.port,
                  resolver.registerServer,
                  resolver.announceUrl,
                  resolver.mailPropertiesFile,
                  gameFile,
                  resolver.playerName);
        });
    }

    /**
     * Skip splash GUI, starts a client session
     */
    private static void startClient(String... args) {
        ClientServerCommandLineParser parser = new ClientServerCommandLineParser(args,
              MegaMekCommandLineFlag.CLIENT.toString(),
              false,
              true,
              false);

        try {
            parser.parse();
        } catch (AbstractCommandLineParser.ParseException e) {
            LOGGER.error(e, String.format(MMLoggingConstants.AP_INCORRECT_ARGUMENTS, e.getMessage(), parser.help()));
            System.exit(1);
        }

        ClientServerCommandLineParser.Resolver resolver = parser.getResolver(null,
              MMConstants.DEFAULT_PORT,
              MMConstants.LOCALHOST,
              PreferenceManager.getClientPreferences().getLastPlayerName());

        LOGGER.info(MMLoggingConstants.SC_STARTING_CLIENT_SERVER, ClientServerCommandLineParser.redactedForLog(args));

        SwingUtilities.invokeLater(() -> {
            MegaMekGUI mmg = new MegaMekGUI();
            mmg.start(false);
            mmg.startClient(resolver.playerName, resolver.serverAddress, resolver.port);
        });
    }

    private static void startGifWriter(String... args) {
        try {
            GifWriter.createGifFromGameSummary(args[0]);
        } catch (IOException e) {
            LOGGER.error(e, "Error creating GIF");
        }
    }

    /**
     * Starts MegaMek's splash GUI
     */
    private static void startGUI() {
        LOGGER.info("Starting MegaMekGUI.");
        SwingUtilities.invokeLater(() -> new MegaMekGUI().start(true));
    }

    /**
     * @param originProject the project that launched MegaMek
     *
     * @return the underlying information for this launch of MegaMek
     */
    public static String getUnderlyingInformation(final String originProject) {
        return getUnderlyingInformation(originProject, MMConstants.PROJECT_NAME);
    }

    /**
     * @param originProject  the launching project
     * @param currentProject the currently described project
     *
     * @return the underlying information for this launch
     */
    public static String getUnderlyingInformation(final String originProject, final String currentProject) {
        final LocalDateTime buildDate = getBuildDate();
        return String.format("""
                    Starting %s v%s
                        Build Date: %s
                        Today: %s
                        Origin Project: %s
                        Java Vendor: %s
                        Java Version: %s
                        Platform: %s %s (%s)
                        System Locale: %s
                        Total memory available to %s: %,.0f GB
                    %s
                        MM Code Revision: %s
                        MML Code Revision: %s
                        MHQ Code Revision: %s
                    """,
              currentProject,
              SuiteConstants.VERSION,
              ((buildDate == null) ? "N/A" : buildDate),
              LocalDate.now(),
              originProject,
              System.getProperty("java.vendor"),
              System.getProperty("java.version"),
              System.getProperty("os.name"),
              System.getProperty("os.version"),
              System.getProperty("os.arch"),
              Locale.getDefault(),
              currentProject,
              Runtime.getRuntime().maxMemory() / Math.pow(2, 30),
              hardwareBlock(),
              Revision.mmRevision(),
              Revision.mmlRevision(),
              Revision.mhqRevision());
    }

    /**
     * @return the CPU, GPU and system memory lines, indented to sit inside {@link #getUnderlyingInformation}
     */
    private static String hardwareBlock() {
        StringJoiner block = new StringJoiner("\n");
        for (String line : HardwareDescription.lines()) {
            block.add("    " + line);
        }
        return block.toString();
    }

    public static @Nullable LocalDateTime getBuildDate() {
        try {
            final URL url = Thread.currentThread().getContextClassLoader().getResource(JarFile.MANIFEST_NAME);

            if (url == null) {
                return null;
            }

            final Attributes attributes = new Manifest(url.openStream()).getMainAttributes();

            return LocalDateTime.parse(attributes.getValue("Build-Date"));
        } catch (Exception ignored) {
            return null;
        }
    }

    public static File getQuickSaveFile() {
        return new File(MMConstants.QUICKSAVE_PATH, MMConstants.QUICKSAVE_FILE + MMConstants.SAVE_FILE_GZ_EXT);
    }

    /**
     * This is used to initialize suite-wide graphical setups.
     *
     * @param currentProject the currently described project
     */
    public static void initializeSuiteGraphicalSetups(final String currentProject) {
        LauncherReadySignal.install();

        // on Mac, use the system setting to color the window top bar light or dark
        // it's not possible to use dark/light based on the current FlatLaf
        System.setProperty("apple.awt.application.appearance", "system");

        // on Mac, override standard behavior of the added main menu, this is different for MML and MHQ
        if (currentProject.equals(MMConstants.PROJECT_NAME) && Desktop.isDesktopSupported()) {
            // The "About" dialog must be handled separately on MML and MHQ
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
                desktop.setAboutHandler(e -> new MMAboutDialog(null).show());
            }
        }

        // Setup Fonts
        FontHandler.initialize();

        // Setup Themes
        UIManager.installLookAndFeel("Flat Light", "com.formdev.flatlaf.FlatLightLaf");
        UIManager.installLookAndFeel("Flat IntelliJ", "com.formdev.flatlaf.FlatIntelliJLaf");
        UIManager.installLookAndFeel("Flat Dark", "com.formdev.flatlaf.FlatDarkLaf");
        UIManager.installLookAndFeel("Flat Darcula", "com.formdev.flatlaf.FlatDarculaLaf");

        // Set a couple of things to make the Swing GUI look more "Mac-like" on Macs
        // Taken from:
        // http://www.devdaily.com/apple/mac/java-mac-native-look/Introduction.shtml
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("com.apple.mrj.application.apple.menu.about.name", currentProject);

        // Setup Button Order Preferences
        ButtonOrderPreferences.getInstance().setButtonPriorities();

        // Set an alternate table row color; it uses alpha and is valid for both dark and light UIs
        UIManager.put("Table.alternateRowColor", TABLE_ALTERNATE_ROW_COLOR);
    }
}
