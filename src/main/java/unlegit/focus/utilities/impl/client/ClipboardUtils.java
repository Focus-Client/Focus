package unlegit.focus.utilities.impl.client;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;

public final class ClipboardUtils {

    private static final Logger logger = LogManager.getLogger();

    private ClipboardUtils() {
    }

    public static boolean copyText(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }

        return set(new StringSelection(text), "text");
    }

    public static boolean copyImage(Image image) {
        if (image == null) {
            return false;
        }

        return set(new ImageTransferable(image), "image");
    }

    public static String getText() {
        try {
            Transferable contents = clipboard().getContents(null);

            if (contents != null && contents.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                return (String) contents.getTransferData(DataFlavor.stringFlavor);
            }
        } catch (Exception exception) {
            logger.warn("Couldn't read the clipboard", exception);
        }

        return "";
    }

    private static boolean set(Transferable contents, String what) {
        try {
            clipboard().setContents(contents, null);
            return true;
        } catch (Exception exception) {
            logger.warn("Couldn't copy {} to the clipboard", what, exception);
            return false;
        }
    }

    private static Clipboard clipboard() {
        return Toolkit.getDefaultToolkit().getSystemClipboard();
    }

    private record ImageTransferable(Image image) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }

            return image;
        }
    }
}
