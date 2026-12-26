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
package megamek.server.admin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import megamek.logging.MMLogger;

/**
 * Reads and writes the master password key file. The file holds only a {@link MasterPasswordKey}, never the
 * password, and is written so that only the account that runs the server can read it (permissions 600 on Linux and
 * macOS, an owner-only access list on Windows).
 */
public final class MasterPasswordFile {
    private static final MMLogger LOGGER = MMLogger.create(MasterPasswordFile.class);

    /** Where the key file lives unless the server is started with {@code -master_password_file}. */
    public static final Path DEFAULT_PATH = Path.of("mmconf", "master_password.key");

    private MasterPasswordFile() {}

    /**
     * @param path the key file
     *
     * @return the key file as the admin login's {@link AdminAccess.KeyStore}
     */
    public static AdminAccess.KeyStore store(Path path) {
        return new AdminAccess.KeyStore() {
            @Override
            public Optional<MasterPasswordKey> read() throws IOException {
                return MasterPasswordFile.read(path);
            }

            @Override
            public void write(MasterPasswordKey key) throws IOException {
                MasterPasswordFile.write(path, key);
            }
        };
    }

    /**
     * @param path the key file
     *
     * @return the key, or empty when the file does not exist (the default password applies)
     *
     * @throws IOException              when the file cannot be read
     * @throws IllegalArgumentException when the file is not a valid key file
     */
    public static Optional<MasterPasswordKey> read(Path path) throws IOException {
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        warnIfOthersCanRead(path);
        String content = Files.readString(path, StandardCharsets.UTF_8).trim();
        return Optional.of(MasterPasswordKey.parse(content));
    }

    /**
     * Saves the key, replacing any earlier one. The file is created with owner-only access before the key is written
     * into it.
     */
    public static void write(Path path, MasterPasswordKey key) throws IOException {
        Path absolute = path.toAbsolutePath();
        Path folder = absolute.getParent();
        if (folder != null) {
            Files.createDirectories(folder);
        }
        Path temporary = Files.createTempFile(folder, "master_password", ".tmp");
        try {
            restrictToOwner(temporary);
            Files.writeString(temporary, key.toLine() + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING,
                      StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
            restrictToOwner(absolute);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Deletes the key file, so the admin password goes back to the default.
     *
     * @return {@code true} if there was a file to delete
     */
    public static boolean delete(Path path) throws IOException {
        return Files.deleteIfExists(path);
    }

    /**
     * Lets only the file's owner read or change it. Where the file system supports neither POSIX permissions nor
     * access lists, a warning is logged and the file is left as the system made it.
     */
    static void restrictToOwner(Path path) throws IOException {
        PosixFileAttributeView posix = Files.getFileAttributeView(path, PosixFileAttributeView.class);
        if (posix != null) {
            posix.setPermissions(PosixFilePermissions.fromString("rw-------"));
            return;
        }
        AclFileAttributeView acl = Files.getFileAttributeView(path, AclFileAttributeView.class);
        if (acl != null) {
            UserPrincipal owner = Files.getOwner(path);
            AclEntry ownerOnly = AclEntry.newBuilder()
                  .setType(AclEntryType.ALLOW)
                  .setPrincipal(owner)
                  .setPermissions(EnumSet.of(AclEntryPermission.READ_DATA, AclEntryPermission.WRITE_DATA,
                        AclEntryPermission.APPEND_DATA, AclEntryPermission.READ_ATTRIBUTES,
                        AclEntryPermission.WRITE_ATTRIBUTES, AclEntryPermission.READ_NAMED_ATTRS,
                        AclEntryPermission.WRITE_NAMED_ATTRS, AclEntryPermission.READ_ACL,
                        AclEntryPermission.WRITE_ACL, AclEntryPermission.DELETE, AclEntryPermission.SYNCHRONIZE))
                  .build();
            acl.setAcl(List.of(ownerOnly));
            return;
        }
        LOGGER.warn("Could not limit {} to its owner on this file system. Make sure only the server account can "
              + "read it.", path.toAbsolutePath());
    }

    /** On Linux and macOS, warns when the key file can be read by other accounts. */
    private static void warnIfOthersCanRead(Path path) throws IOException {
        PosixFileAttributeView posix = Files.getFileAttributeView(path, PosixFileAttributeView.class);
        if (posix == null) {
            return;
        }
        Set<PosixFilePermission> permissions = posix.readAttributes().permissions();
        boolean groupCanRead = permissions.contains(PosixFilePermission.GROUP_READ);
        boolean othersCanRead = permissions.contains(PosixFilePermission.OTHERS_READ);
        if (groupCanRead || othersCanRead) {
            LOGGER.warn("{} can be read by other accounts. Run: chmod 600 {}", path.toAbsolutePath(),
                  path.toAbsolutePath());
        }
    }
}
