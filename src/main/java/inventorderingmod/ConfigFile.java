package inventorderingmod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Writes settings so that a failure leaves the old file as it was. */
final class ConfigFile {
    private ConfigFile() {
    }

    /** @return whether it was saved */
    static boolean write(Path file, String text) {
        try {
            Path draft = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(draft, text);
            Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            InventoryLayoutClient.LOGGER.error("Can't save {}", file, e);
            return false;
        }
    }
}
